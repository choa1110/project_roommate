package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.Gender;
import com.hyun.project_roommate.domain.Member;
import com.hyun.project_roommate.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final CampusVerification verification;

    @Transactional
    public void verify(String email, String code) {
        var member = memberRepository.findLockedByEmail(email).orElseThrow();
        var proof = verification.consume(member, code);
        String hash = proof.hash();
        if (memberRepository.existsByCampusEmailHashAndIdNot(hash, member.getId()))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT);
        member.verifyCampus(hash, proof.domain());
        try {
            memberRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException conflict) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT);
        }
    }

    @Transactional
    public void choose(String email, String campus) {
        if (campus == null || verification.available(campus).isEmpty())
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        var member = memberRepository.findLockedByEmail(email).orElseThrow();
        verification.invalidate(member.getId());
        member.updateCampus(campus);
    }

    @Transactional
    public void updateProfile(String email, Gender gender, String campus, String nickname) {
        Member member = memberRepository.findLockedByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("회원이 없습니다."));

        if (!member.isCampusVerified() || !campus.equals(member.getCampus()))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        if (nickname != null) {
            if (nickname.isBlank()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
            ListingRules.rejectContact(nickname);
            member.rename(nickname);
        }
        member.updateGender(gender);

    }
}