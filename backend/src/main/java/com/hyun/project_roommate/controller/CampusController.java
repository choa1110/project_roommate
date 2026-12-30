package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.repository.MemberRepository;
import com.hyun.project_roommate.service.*;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/members/campus")
@RequiredArgsConstructor
public class CampusController {
    private final MemberRepository members;
    private final CampusVerification verification;
    private final MemberService profiles;

    public record Input(String address, String code) {
        @Override public String toString() { return "Input[redacted]"; }
    }
    @GetMapping("/domains")
    public List<String> domains(Principal user) {
        return verification.available(members.findByEmail(user.getName()).orElseThrow().getCampus());
    }
    @PostMapping("/request")
    public ResponseEntity<Void> request(Principal user, @RequestBody Input input) {
        verification.request(members.findByEmail(user.getName()).orElseThrow(), input.address());
        return ResponseEntity.accepted().build();
    }
    @PostMapping("/confirm")
    public ResponseEntity<Void> confirm(Principal user, @RequestBody Input input) {
        profiles.verify(user.getName(), input.code());
        return ResponseEntity.noContent().build();
    }
}
