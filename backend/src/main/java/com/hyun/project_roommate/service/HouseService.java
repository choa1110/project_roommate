package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.House;
import com.hyun.project_roommate.domain.HouseLike;
import com.hyun.project_roommate.domain.Member;
import com.hyun.project_roommate.dto.HouseCreateDto;
import com.hyun.project_roommate.dto.HouseDetailDto;
import com.hyun.project_roommate.repository.HouseLikeRepository;
import com.hyun.project_roommate.repository.HouseRepository;
import com.hyun.project_roommate.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HouseService {
    private final WriteGuard guard;

    private final VideoCleanup cleanup;
    private final HouseRepository houseRepository;
    private final MemberRepository memberRepository;
    private final com.hyun.project_roommate.repository.ChatBlockRepository blocks;

    private Visibility scope(String email) {
        return Visibility.forUser(memberRepository.findByEmail(email).orElseThrow(), blocks);
    }
    private final HouseLikeRepository houseLikeRepository;

    @Transactional
    public Long save(String email, HouseCreateDto dto) {
        Member writer = memberRepository.findLockedByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));
        if(writer.getCampus() == null){
            throw new IllegalArgumentException("학교를 먼저 선택해주세요.");
        }

        ListingRules.check(dto.getTitle(),dto.getDescription(),dto.getAddress(),dto.getAvailableFrom(),dto.getHouseType());
        ListingRules.money(dto.getRent(),dto.getDeposit());
        if ((dto.getRooms()!=null && dto.getRooms()<0) || (dto.getArea()!=null && (!Double.isFinite(dto.getArea()) || dto.getArea()<0)))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        String address = dto.getAddress()==null ? null : dto.getAddress().strip();
        String title = dto.getTitle().strip();
        if (address!=null && !address.isBlank() && houseRepository.existsByWriterAndCampusAndTitleIgnoreCaseAndAddressIgnoreCase(writer,writer.getCampus(),title,address))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT);
        guard.check(writer.getId(),"house",title,address,dto.getRent(),dto.getDescription());
        House house = House.builder()
                .title(title)
                .description(dto.getDescription())
                .houseType(dto.getHouseType())
                .rent(dto.getRent())
                .deposit(dto.getDeposit())
                .address(address)
                .area(dto.getArea())
                .rooms(dto.getRooms())
                .availableFrom(dto.getAvailableFrom())
                .campus(writer.getCampus())
                .writer(writer)
                .build();

        house.attachPhoto(PhotoCodec.normalize(dto.getPhoto(), 1000));
        return houseRepository.save(house).getId();
    }

    @Transactional(readOnly = true)
    public String photo(Long id, String email) {
        var house = houseRepository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        Visibility.require(house.getPhoto() != null && scope(email).house(house));
        return house.getPhoto().encoded();
    }

    @Transactional(readOnly = true)
    public List<HouseDetailDto> getHouses(String email) {
        Member member = memberRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));
        if(member.getCampus() == null) return new ArrayList<>();

        var liked = new java.util.HashSet<>(houseLikeRepository.likedHouseIds(member));
        // 내 학교 주변 매물만 가져오기
        return houseRepository.findByCampusOrderByCreatedDateDesc(member.getCampus())
                .stream().filter(Visibility.forUser(member,blocks)::house).map(house -> new HouseDetailDto(house, liked.contains(house.getId()))).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public HouseDetailDto findById(Long id, String email) {
        House house = houseRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("해당 매물이 없습니다. id=" + id));

        Visibility.require(scope(email).house(house));
        boolean isLiked = false;

        if (email != null && !email.equals("anonymousUser")) {
            Member member = memberRepository.findByEmail(email).orElse(null);
            if (member != null) {
                isLiked = houseLikeRepository.findByMemberAndHouse(member, house).isPresent();
            }
        }

        return new HouseDetailDto(house, isLiked);
    }

    @Transactional
    public void delete(Long id, String email) {
        House house = houseRepository.findLockedById(id)
                .orElseThrow(() -> new IllegalArgumentException("해당 매물이 없습니다. id=" + id));

        if (!house.getWriter().getEmail().equals(email)) {
            throw new org.springframework.security.access.AccessDeniedException("삭제 권한이 없습니다.");
        }
        cleanup.retire(id,house.getVideoUrl());
        houseLikeRepository.deleteByHouse(house);
        houseRepository.delete(house);
    }

    @Transactional(readOnly = true)
    public List<HouseDetailDto> getMyHouses(String email){
        var member = memberRepository.findByEmail(email).orElseThrow();
        var liked = new java.util.HashSet<>(houseLikeRepository.likedHouseIds(member));
        return houseRepository.findByWriter_EmailOrderByCreatedDateDesc(email)
                .stream().filter(Visibility.forUser(member,blocks)::house).map(house -> new HouseDetailDto(house, liked.contains(house.getId()))).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<HouseDetailDto> favorites(String email) {
        var member = memberRepository.findByEmail(email).orElseThrow();
        var view = Visibility.forUser(member,blocks);
        return houseLikeRepository.findByMemberOrderByIdDesc(member).stream().filter(l -> view.house(l.getHouse()))
                .map(like -> new HouseDetailDto(like.getHouse(), true)).toList();
    }

    @Transactional
    public void unlike(Long id, String email) {
        var member=memberRepository.findByEmail(email).orElseThrow();
        var house=houseRepository.findLockedById(id).orElseThrow();
        houseLikeRepository.findByMemberAndHouse(member,house).ifPresent(like->{
            houseLikeRepository.delete(like);
            house.removeLike();
        });
    }

    @Transactional
    public boolean toggleLike(Long houseId, String email) {
        Member member = memberRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        House house = houseRepository.findLockedById(houseId)
                .orElseThrow(() -> new IllegalArgumentException("매물을 찾을 수 없습니다."));

        Visibility.require(Visibility.forUser(member,blocks).house(house));
        guard.check(member.getId(),"like",houseId);
        Optional<HouseLike> existingLike = houseLikeRepository.findByMemberAndHouse(member, house);

        if (existingLike.isPresent()) {
            houseLikeRepository.delete(existingLike.get());
            house.removeLike();
            return false;
        } else {
            HouseLike newLike = HouseLike.builder()
                    .member(member)
                    .house(house)
                    .build();
            houseLikeRepository.save(newLike);
            house.addLike();
            return true;
        }
    }
}