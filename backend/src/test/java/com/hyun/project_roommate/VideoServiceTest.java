package com.hyun.project_roommate;

import com.hyun.project_roommate.domain.*;
import com.hyun.project_roommate.repository.HouseRepository;
import com.hyun.project_roommate.service.VideoService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.access.AccessDeniedException;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VideoServiceTest {
    @Test void signedSizeAndTrustedManifest() {
        var houses = mock(HouseRepository.class);
        var s3 = mock(S3Client.class);
        var writer = Member.builder().email("writer@example.invalid").build();
        var house = House.builder().writer(writer).build();
        when(houses.findLockedById(7L)).thenReturn(Optional.of(house));
        try (var signer = S3Presigner.builder().region(Region.US_EAST_1).credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "local-only"))).build()) {
            var videos = new VideoService(signer, houses, s3);
            ReflectionTestUtils.setField(videos, "sourceBucket", "input-test");
            ReflectionTestUtils.setField(videos, "outputBucket", "output-test");
            ReflectionTestUtils.setField(videos, "cloudFrontUrl", "https://media.example.invalid");
            String owner = writer.getEmail();
            assertThrows(IllegalArgumentException.class, () -> videos.generatePresignedUrl(7L,"mp4",0L,owner));
            assertThrows(IllegalArgumentException.class, () -> videos.generatePresignedUrl(7L,"mp4",52428801L,owner));
            ReflectionTestUtils.setField(videos, "outputBucket", "");
            assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> videos.generatePresignedUrl(7L,"mp4",1024L,owner));
            ReflectionTestUtils.setField(videos, "outputBucket", "output-test");
            String signed = videos.generatePresignedUrl(7L, "mp4", 1024L, owner);
            assertTrue(signed.contains("content-length"));
            videos.acknowledgeUpload(7L, owner);
            assertEquals(VideoStatus.PROCESSING, house.getVideoStatus());
            assertThrows(AccessDeniedException.class, () -> videos.refresh(7L, "other@example.invalid"));
            verifyNoInteractions(s3);
            var key = java.net.URI.create(house.getVideoUrl()).getPath().substring(1);
            assertTrue(key.matches("hls/7_[a-f0-9-]{36}/index[.]m3u8"));
            when(s3.headObject(HeadObjectRequest.builder().bucket("output-test").key(key).build()))
                    .thenThrow(S3Exception.builder().statusCode(404).build())
                    .thenReturn(HeadObjectResponse.builder().contentLength(400L).build());
            assertEquals(VideoStatus.PROCESSING, videos.refresh(7L, owner));
            assertEquals(VideoStatus.COMPLETED, videos.refresh(7L, owner));
            var cleanup = mock(com.hyun.project_roommate.service.VideoCleanup.class);
            ReflectionTestUtils.setField(videos, "cleanup", cleanup);
            String playing = house.getVideoUrl();
            assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> videos.generatePresignedUrl(7L,"mp4",1024L,owner));
            assertThrows(AccessDeniedException.class, () -> videos.remove(7L, "other@example.invalid"));
            assertEquals(playing, house.getVideoUrl());
            verifyNoInteractions(cleanup);
            videos.remove(7L, owner);
            videos.remove(7L, owner);
            verify(cleanup, times(1)).retire(7L, playing);
            assertNull(house.getVideoUrl());
            assertEquals(VideoStatus.NONE, house.getVideoStatus());
        }
    }
}
