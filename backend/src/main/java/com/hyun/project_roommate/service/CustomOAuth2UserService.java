package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.Member;
import com.hyun.project_roommate.repository.MemberRepository;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final MemberRepository memberRepository;

    private final BetaAccess access;
    public CustomOAuth2UserService(MemberRepository memberRepository, BetaAccess access) {
        this.access = access;
        this.memberRepository = memberRepository;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {

        // 구글 서버에서 유저 정보 가져오기
        OAuth2User oAuth2User = super.loadUser(userRequest);



        // 필요한 정보 추출
        String provider = userRequest.getClientRegistration().getRegistrationId(); // "google"
        String providerId = oAuth2User.getAttribute("sub"); // 구글 고유 ID
        String email = oAuth2User.getAttribute("email");
        String name = oAuth2User.getAttribute("name");

        if (!"google".equals(provider) || providerId == null || providerId.isBlank()
                || email == null || email.isBlank() || !Boolean.TRUE.equals(oAuth2User.getAttribute("email_verified"))) {
            throw new OAuth2AuthenticationException("invalid_identity");
        }

        if (!access.allows(email)) throw new OAuth2AuthenticationException("invite_required");
        // DB 저장 (가입되어 있으면 조회, 없으면 새로 가입)
        Member member = memberRepository.findByEmail(email)
                .orElseGet(() -> {
                    Member newMember = Member.builder()
                            .email(email)
                            .name(name)
                            .provider(provider)
                            .providerId(providerId)
                            .build();

                    return memberRepository.save(newMember);
                });



        if (!provider.equals(member.getProvider()) || !providerId.equals(member.getProviderId())) {
            throw new OAuth2AuthenticationException("identity_mismatch");
        }
        return oAuth2User;
    }
}
