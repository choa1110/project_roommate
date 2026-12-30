package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.service.*;
import com.hyun.project_roommate.repository.MemberRepository;
import java.security.Principal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/members/campus")
public class DirectoryController {
    private final CampusDirectory directory;
    private final MemberService profiles;
    private final MemberRepository members;
    @Value("${APP_REVIEWER_EMAIL:}") private String reviewer;

    public record Choice(String school) {}
    @GetMapping("/schools")
    public Map<String,List<String>> list() {
        Map<String,List<String>> schools = new TreeMap<>();
        directory.schools().forEach(s -> schools.put(s,new ArrayList<>()));
        directory.entries(false).forEach(e -> schools.computeIfAbsent(e.school(),s -> new ArrayList<>()).add(e.domain()));
        return schools;
    }
    @PostMapping("/select")
    public void select(Principal principal,@RequestBody Choice choice) {
        profiles.choose(principal.getName(),choice.school());
    }
    @PostMapping("/suggest")
    public void suggest(Principal principal,@RequestBody Choice choice) {
        directory.suggest(members.findByEmail(principal.getName()).orElseThrow().getId(),choice.school());
    }
    private void requireReviewer(Principal user) {
        if (reviewer.isBlank() || !reviewer.equalsIgnoreCase(user.getName())) throw new ResponseStatusException(FORBIDDEN);
    }
    @GetMapping("/admin")
    public Map<String,Object> admin(Principal user) {
        requireReviewer(user);
        return Map.of("pending",directory.pending(),"entries",directory.entries(true));
    }
    @PutMapping("/admin")
    public void edit(Principal user,@RequestBody CampusDirectory.Entry entry) {
        requireReviewer(user);
        directory.manage(entry);
    }
}
