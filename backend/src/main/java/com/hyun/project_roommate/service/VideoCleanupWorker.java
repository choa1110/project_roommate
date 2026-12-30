package com.hyun.project_roommate.service;

import java.time.Instant;
import java.sql.Timestamp;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;

@Component
@EnableScheduling
@ConditionalOnProperty(name={"app.video.enabled","app.video.cleanup-enabled"},havingValue="true")
public class VideoCleanupWorker {
    private final JdbcTemplate db;
    private final S3Client s3;
    private final String source, output;

    public VideoCleanupWorker(JdbcTemplate db,S3Client s3,@Value("${cloud.aws.s3.bucket.source}") String source,
                              @Value("${AWS_S3_BUCKET_OUTPUT:}") String output) {
        this.db=db;
        this.s3=s3;
        this.source=source;
        this.output=output;
    }

    @Scheduled(fixedDelay=300000)
    public void process() {
        if (source.isBlank() || output.isBlank() || source.equals(output)) return;
        var due=db.queryForList("select asset from video_cleanup where due<=current_timestamp and attempts<8 order by due limit 10",String.class);
        for (String asset:due) {
            if (!VideoCleanup.valid(asset)) continue;
            if (db.update("update video_cleanup set due=?, attempts=attempts+1 where asset=? and due<=current_timestamp",
                    Timestamp.from(Instant.now().plusSeconds(3600)),asset)!=1) continue;
            try {
                String prefix="hls/"+asset+"/";
                s3.deleteObject(b->b.bucket(source).key("raw/"+asset+".mp4"));
                var request=ListObjectsV2Request.builder().bucket(output).prefix(prefix).build();
                for (var file:s3.listObjectsV2Paginator(request).contents()) {
                    if (file.key().startsWith(prefix)) s3.deleteObject(b->b.bucket(output).key(file.key()));
                }
                db.update("delete from video_cleanup where asset=?",asset);
            } catch (software.amazon.awssdk.core.exception.SdkException failed) {
                // Retain failed work for retry. Do not log object keys or signed requests.
            }
        }
    }
}
