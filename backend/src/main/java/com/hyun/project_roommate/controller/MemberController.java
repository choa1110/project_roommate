package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.domain.Member;
import com.hyun.project_roommate.dto.ProfileUpdateRequestDto;
import com.hyun.project_roommate.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hyun.project_roommate.service.MemberService;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;


@RestController
@RequiredArgsConstructor
public class MemberController {

    private final MemberRepository memberRepository;

    private final MemberService memberService;
    private final com.hyun.project_roommate.service.AccountService accounts;

    public record Withdrawal(Long memberId, String confirmation) {}

    @org.springframework.web.bind.annotation.DeleteMapping("/api/members/me")
    public ResponseEntity<Void> withdraw(@AuthenticationPrincipal User user, @RequestBody Withdrawal input) {
        accounts.withdraw(user.getUsername(), input.memberId(), input.confirmation());
        return ResponseEntity.noContent().build();
    }

    public record ProfilePhoto(String photo) {
        @Override public String toString() { return "ProfilePhoto[redacted]"; }
    }

    @PutMapping("/api/members/photo")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<Void> photo(Authentication auth, @RequestBody ProfilePhoto input) {
        var me = memberRepository.findByEmail(auth.getName()).orElseThrow();
        me.changePhoto(com.hyun.project_roommate.service.PhotoCodec.normalize(input.photo(), 256));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/api/members/profile")
    public ResponseEntity<String> updateProfile(
            Authentication authentication,
            @jakarta.validation.Valid @RequestBody ProfileUpdateRequestDto requestDto) {

        String email = authentication.getName();

        memberService.updateProfile(email, requestDto.getGender(), requestDto.getCampus().strip(), requestDto.getNickname());

        return ResponseEntity.ok("프로필 업데이트 완료!");
    }
    @GetMapping("/api/members/me")
    public Member getMyInfo(@AuthenticationPrincipal User user) {
        return memberRepository.findByEmail(user.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("회원이 존재하지 않습니다."));
    }
}