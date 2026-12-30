package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.House;
import com.hyun.project_roommate.domain.VideoStatus;
import com.hyun.project_roommate.repository.HouseRepository;
import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "app.video.enabled", havingValue = "true")
public class VideoService {

    @org.springframework.beans.factory.annotation.Autowired
    private VideoCleanup cleanup;
    private final S3Presigner s3Presigner;
    private final HouseRepository houseRepository;
    private final S3Client s3;

    @Value("${AWS_S3_BUCKET_OUTPUT:}")
    private String outputBucket;

    @Value("${cloud.aws.s3.bucket.source}")
    private String sourceBucket;

    @Value("${cloud.aws.cloudfront.url}")
    private String cloudFrontUrl;

    /**
     * Step 1: Generates a Presigned URL for direct upload from the client to S3.
     * This avoids overloading the backend with large video files.
     */
    @Transactional
    public String generatePresignedUrl(Long houseId, String extension, Long bytes, String email) {
        House house = houseRepository.findLockedById(houseId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid house ID"));
        if (!email.equals(house.getWriter().getEmail())) {
            throw new org.springframework.security.access.AccessDeniedException("Writer only");
        }

        if (house.isHidden()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (!"mp4".equalsIgnoreCase(extension)) throw new IllegalArgumentException("MP4 required");
        if (bytes == null || bytes < 1 || bytes > 50L * 1024 * 1024) throw new IllegalArgumentException("Invalid size");
        if (outputBucket.isBlank() || outputBucket.equals(sourceBucket) || !cloudFrontUrl.matches("https://[a-zA-Z0-9.-]+"))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        // Issuing a new upload must never retire a playable video.
        if (house.getVideoUrl()!=null) throw new ResponseStatusException(HttpStatus.CONFLICT);
        String cleanExtension = "mp4";
        String fileName = houseId + "_" + UUID.randomUUID() + "." + cleanExtension;
        String sourceKey = "raw/" + fileName;

        PutObjectRequest objectRequest = PutObjectRequest.builder()
                .bucket(sourceBucket)
                .key(sourceKey)
                .contentLength(bytes)
                .contentType("video/mp4")
                .build();

        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(10))
                .putObjectRequest(objectRequest)
                .build();

        PresignedPutObjectRequest presignedRequest = s3Presigner.presignPutObject(presignRequest);
        String uploadUrl = presignedRequest.url().toString();

        String folder = fileName.substring(0, fileName.length() - 4);
        String streamingUrl = cloudFrontUrl + "/hls/" + folder + "/index.m3u8";
        house.updateVideo(streamingUrl, VideoStatus.PROCESSING);

        return uploadUrl;
    }

    @Transactional
    public void remove(Long houseId, String email) {
        House house = houseRepository.findLockedById(houseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!email.equals(house.getWriter().getEmail()))
            throw new org.springframework.security.access.AccessDeniedException("Writer only");
        if (house.getVideoUrl() == null) return;
        cleanup.retire(houseId, house.getVideoUrl());
        house.updateVideo(null, VideoStatus.NONE);
    }

    // Client acknowledgement only.
    @Transactional
    public void acknowledgeUpload(Long houseId, String email) {
        House house = houseRepository.findLockedById(houseId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid house ID"));
        if (!email.equals(house.getWriter().getEmail())) {
            throw new org.springframework.security.access.AccessDeniedException("Writer only");
        }
        if (house.getVideoStatus() != VideoStatus.PROCESSING) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT);
        }
    }

    @Transactional
    public VideoStatus refresh(Long houseId, String email) {
        var house = houseRepository.findLockedById(houseId).orElseThrow();
        if (!email.equals(house.getWriter().getEmail()))
            throw new org.springframework.security.access.AccessDeniedException("Writer only");
        if (house.getVideoStatus() != VideoStatus.PROCESSING) return house.getVideoStatus();
        String prefix = cloudFrontUrl + "/";
        String url = house.getVideoUrl();
        if (outputBucket.isBlank() || !prefix.startsWith("https://") || url == null || !url.startsWith(prefix))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        String key = url.substring(prefix.length());
        if (!key.matches("hls/" + houseId + "_[a-f0-9-]{36}/index[.]m3u8"))
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        try {
            var manifest = s3.headObject(HeadObjectRequest.builder().bucket(outputBucket).key(key).build());
            if (manifest.contentLength() != null && manifest.contentLength() > 0)
                house.updateVideoStatus(VideoStatus.COMPLETED);
        } catch (S3Exception ex) {
            if (ex.statusCode() != 404) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        } catch (software.amazon.awssdk.core.exception.SdkClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        }
        return house.getVideoStatus();
    }
}
