package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.dto.HouseCreateDto;
import com.hyun.project_roommate.service.HouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import com.hyun.project_roommate.service.VideoService;
import java.util.Optional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequiredArgsConstructor
public class HouseController {

    private final HouseService houseService;
    private final Optional<VideoService> videoService;

    private VideoService video() {
        return videoService.orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
    }

    // 매물 목록 조회
    @GetMapping("/api/houses/{id}/photo")
    public ResponseEntity<String> photo(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(houseService.photo(id, user.getUsername()));
    }

    @GetMapping("/api/houses")
    public ResponseEntity<?> getHouses(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(houseService.getHouses(user.getUsername()));
    }

    // 매물 등록
    @PostMapping("/api/houses")
    public Long saveHouse(@RequestBody HouseCreateDto dto, @AuthenticationPrincipal User user) {
        return houseService.save(user.getUsername(), dto);
    }

    // 매물 상세 조회
    @GetMapping("/api/houses/{id}")
    public ResponseEntity<?> getHouseDetail(@PathVariable Long id, Authentication authentication) {
        String email = null;

        if (authentication != null && authentication.isAuthenticated() && !authentication.getPrincipal().equals("anonymousUser")) {
            email = authentication.getName();
        }

        return ResponseEntity.ok(houseService.findById(id, email));
    }

    // 매물 삭제
    @DeleteMapping("/api/houses/{id}")
    public ResponseEntity<String> deleteHouse(@PathVariable Long id, @AuthenticationPrincipal User user) {
        houseService.delete(id, user.getUsername());
        return ResponseEntity.ok("매물 삭제 완료");
    }

    @GetMapping("/api/my/favorites")
    public ResponseEntity<?> favorites(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(houseService.favorites(user.getUsername()));
    }

    @GetMapping("/api/my/houses")
    public ResponseEntity<?> getMyHouses(@AuthenticationPrincipal org.springframework.security.core.userdetails.User user) {
        return ResponseEntity.ok(houseService.getMyHouses(user.getUsername()));
    }

    @DeleteMapping("/api/houses/{id}/like")
    public void removeLike(@PathVariable Long id, @AuthenticationPrincipal User user) {
        houseService.unlike(id,user.getUsername());
    }

    @PostMapping("/api/houses/{id}/like")
    public ResponseEntity<Boolean> toggleLike(@PathVariable Long id, @AuthenticationPrincipal org.springframework.security.core.userdetails.User user){
        boolean isLiked = houseService.toggleLike(id, user.getUsername());
        return ResponseEntity.ok(isLiked);
    }

    @DeleteMapping("/api/houses/{id}/video")
    public ResponseEntity<Void> removeVideo(@PathVariable Long id, @AuthenticationPrincipal User user) {
        video().remove(id, user.getUsername());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/houses/{id}/video-upload-url")
    public ResponseEntity<String> getUploadUrl(
            @PathVariable Long id,
            @RequestParam(value = "extension", defaultValue = "mp4") String extension,
            @RequestParam(required = false) Long bytes, @AuthenticationPrincipal User user) {
        String uploadUrl = video().generatePresignedUrl(id, extension, bytes, user.getUsername());
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(uploadUrl);
    }

    @PostMapping("/api/houses/{id}/video-refresh")
    public String refresh(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return video().refresh(id, user.getUsername()).name();
    }

    @PostMapping("/api/houses/{id}/video-complete")
    public ResponseEntity<String> completeVideo(@PathVariable Long id, @AuthenticationPrincipal User user) {
        video().acknowledgeUpload(id, user.getUsername());
        return ResponseEntity.ok("영상 업로드 접수");
    }
}