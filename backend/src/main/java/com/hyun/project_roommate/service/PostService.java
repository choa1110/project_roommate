package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.FreePost;
import com.hyun.project_roommate.domain.Member;
import com.hyun.project_roommate.domain.Post;
import com.hyun.project_roommate.dto.*;
import com.hyun.project_roommate.repository.FreePostRepository;
import com.hyun.project_roommate.repository.MemberRepository;
import com.hyun.project_roommate.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostService {
    private final WriteGuard guard;

    private final PostRepository postRepository;
    private final MemberRepository memberRepository;
    private final com.hyun.project_roommate.repository.ChatBlockRepository blocks;

    private Visibility scope(String email) {
        return Visibility.forUser(memberRepository.findByEmail(email).orElseThrow(), blocks);
    }
    private final FreePostRepository freePostRepository;

    @Transactional
    public Long save(String email, PostCreateDto dto) {
        Member writer = memberRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));
        if (writer.getCampus() == null) {
            throw new IllegalArgumentException("학교를 먼저 선택해주세요.");
        }

        Post post = Post.builder()
                .title(dto.getTitle())
                .content(dto.getContent())
                .campus(writer.getCampus())
                .gender(writer.getGender())
                .rent(dto.getRent())
                .deposit(dto.getDeposit())
                .writer(writer)
                .location(dto.getLocation())
                .moveInDate(dto.getMoveInDate())
                .smokingOk(dto.getSmokingOk())
                .build();

        ListingRules.check(dto.getTitle(),dto.getContent(),dto.getLocation(),dto.getMoveInDate(),dto.getLifestyle());
        ListingRules.money(dto.getRent(),dto.getDeposit());
        post.changeHabits(dto.getLifestyle());
        guard.check(writer.getId(),"roommate",dto.getTitle(),dto.getContent(),dto.getRent(),dto.getLocation());
        return postRepository.save(post).getId();
    }

    @Transactional(readOnly = true)
    public List<PostDto> getRoommatePosts(String email) {
        Member member = memberRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));

        if (member.getCampus() == null) {
            return new ArrayList<>();
        }

        return postRepository.findByCampusAndGenderOrderByCreatedDateDesc(member.getCampus(), member.getGender())
                .stream().filter(scope(email)::post).map(PostDto::new).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<FreeBoardListDto> getFreePosts(String email, Long cursorId, int size) {
        Member member = memberRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));
        if (member.getCampus() == null) return new ArrayList<>();

        if(size<1 || size>500) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        PageRequest pageRequest = PageRequest.of(0, size);
        var viewer=scope(email);
        List<FreeBoardListDto> result=new ArrayList<>();
        // Fill the visible page even when some rows are hidden or blocked.
        while(result.size()<size) {
            var batch=cursorId==null
                ? freePostRepository.findByCampusOrderByIdDesc(member.getCampus(),pageRequest)
                : freePostRepository.findByCampusAndIdLessThanOrderByIdDesc(member.getCampus(),cursorId,pageRequest);
            for(var item:batch) {
                if(viewer.free(item)) result.add(new FreeBoardListDto(item));
                if(result.size()==size) return result;
            }
            if(batch.size()<size) break;
            cursorId=batch.get(batch.size()-1).getId();
        }
        return result;
    }

    @Transactional(readOnly = true)
    public PostDto findById(Long id, String email) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Visibility.require(scope(email).post(post));
        return new PostDto(post);
    }

    @Transactional
    public Long update(Long id, String email, PostUpdateDto dto) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!post.getWriter().getEmail().equals(email)) {
            throw new org.springframework.security.access.AccessDeniedException("글을 수정할 권한이 없습니다.");
        }

        ListingRules.check(dto.getTitle(),dto.getContent(),dto.getLocation(),dto.getMoveInDate(),dto.getLifestyle());
        ListingRules.money(dto.getRent(),dto.getDeposit());
        post.changeHabits(dto.getLifestyle());
        post.update(dto.getTitle(),
                dto.getContent(),
                dto.getRent(),
                dto.getDeposit(),
                dto.getLocation(),
                dto.getMoveInDate(),
                dto.getSmokingOk()
        );

        return id;
    }

    @Transactional
    public void delete(Long id, String email) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!post.getWriter().getEmail().equals(email)) {
            throw new org.springframework.security.access.AccessDeniedException("글을 삭제할 권한이 없습니다.");
        }

        postRepository.delete(post);
    }

    @Transactional
    public Long saveFreePost(String email, FreePostCreateDto dto) {
        Member writer = memberRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));

        ListingRules.check(dto.getTitle(),dto.getContent());
        FreePost freePost = FreePost.builder()
                .title(dto.getTitle())
                .content(dto.getContent())
                .campus(writer.getCampus())
                .writer(writer)
                .build();

        guard.check(writer.getId(),"free",dto.getTitle(),dto.getContent());
        return freePostRepository.save(freePost).getId();
    }

    @Transactional(readOnly = true)
    public FreeBoardListDto getFreePostDetail(Long id, String email) {
        FreePost freePost = freePostRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Visibility.require(scope(email).free(freePost));
        return new FreeBoardListDto(freePost);
    }

    @Transactional
    public void deleteFreePost(Long id, String email) {
        FreePost freePost = freePostRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!freePost.getWriter().getEmail().equals(email)) {
            throw new org.springframework.security.access.AccessDeniedException("글을 삭제할 권한이 없습니다.");
        }
        freePostRepository.delete(freePost);
    }

    @Transactional
    public Long updateFreePost(Long id, String email, FreeBoardUpdateDto dto) {
        FreePost freePost = freePostRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!freePost.getWriter().getEmail().equals(email)) {
            throw new org.springframework.security.access.AccessDeniedException("글을 수정할 권한이 없습니다.");
        }
        ListingRules.check(dto.getTitle(),dto.getContent());
        freePost.update(dto.getTitle(), dto.getContent());

        return id;
    }

    @Transactional(readOnly = true)
    public List<PostDto> getMyRoommatePosts(String email){
        return postRepository.findByWriter_EmailOrderByCreatedDateDesc(email)
                .stream().filter(scope(email)::post).map(PostDto::new).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<FreeBoardListDto> getMyFreePosts(String email){
        return freePostRepository.findByWriter_EmailOrderByCreatedDateDesc(email)
                .stream().filter(scope(email)::free).map(FreeBoardListDto::new).collect(Collectors.toList());
    }
}