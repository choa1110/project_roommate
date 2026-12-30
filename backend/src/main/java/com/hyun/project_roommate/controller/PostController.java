package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.dto.FreeBoardUpdateDto;
import com.hyun.project_roommate.dto.FreePostCreateDto;
import com.hyun.project_roommate.dto.PostCreateDto;
import com.hyun.project_roommate.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.PageRequest;

@RestController
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @GetMapping("/api/roommates")
    public ResponseEntity<?> getPosts(
            @RequestParam(required = false) String type,
            @AuthenticationPrincipal User user){
        return ResponseEntity.ok(postService.getRoommatePosts(user.getUsername()));
    }

    @PostMapping("api/roommates")
    public Long savePost(@RequestBody PostCreateDto dto, @AuthenticationPrincipal User user){
        return postService.save(user.getUsername(), dto);
    }

    // 상세 보기
    @GetMapping("/api/roommates/{id}")
    public ResponseEntity<?> getPostDetail(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(postService.findById(id, user.getUsername()));
    }

    // 게시글 수정
    @PutMapping("/api/roommates/{id}")
    public ResponseEntity<Long> updatePost(
            @PathVariable Long id,
            @RequestBody com.hyun.project_roommate.dto.PostUpdateDto dto,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(postService.update(id, user.getUsername(), dto));
    }

    // 게시글 삭제
    @DeleteMapping("/api/roommates/{id}")
    public ResponseEntity<String> deletePost(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        postService.delete(id, user.getUsername());
        return ResponseEntity.ok("삭제 완료");
    }

    @GetMapping("/api/free-posts")
    public ResponseEntity<?> getPosts(
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal User user){
        return ResponseEntity.ok(postService.getFreePosts(user.getUsername(), cursor, size));
    }

    @PostMapping("/api/free-posts")
    public Long saveFreePost(@RequestBody FreePostCreateDto dto, @AuthenticationPrincipal org.springframework.security.core.userdetails.User user){
        return postService.saveFreePost(user.getUsername(), dto);
    }

    // 자유게시판 상세 보기
    @GetMapping("/api/free-posts/{id}")
    public ResponseEntity<?> getFreePostDetail(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(postService.getFreePostDetail(id, user.getUsername()));
    }

    // 자유게시판 수정
    @PutMapping("/api/free-posts/{id}")
    public ResponseEntity<Long> updateFreePost(
            @PathVariable Long id,
            @RequestBody FreeBoardUpdateDto dto,
            @AuthenticationPrincipal org.springframework.security.core.userdetails.User user) {
        return ResponseEntity.ok(postService.updateFreePost(id, user.getUsername(), dto));
    }

    // 자유게시판 글 삭제
    @DeleteMapping("/api/free-posts/{id}")
    public ResponseEntity<String> deleteFreePost(@PathVariable Long id, @AuthenticationPrincipal org.springframework.security.core.userdetails.User user) {
        postService.deleteFreePost(id, user.getUsername());
        return ResponseEntity.ok("자유게시판 글 삭제 완료");
    }

    @GetMapping("/api/my/roommates")
    public ResponseEntity<?> getMyRoommates(@AuthenticationPrincipal org.springframework.security.core.userdetails.User user){
        return ResponseEntity.ok(postService.getMyRoommatePosts(user.getUsername()));
    }

    @GetMapping("/api/my/free-posts")
    public ResponseEntity<?> getMyFreePosts(@AuthenticationPrincipal org.springframework.security.core.userdetails.User user) {
        return ResponseEntity.ok(postService.getMyFreePosts(user.getUsername()));
    }
}
