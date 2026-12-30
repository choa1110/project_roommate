package com.hyun.project_roommate.service;

import java.time.*;
import java.sql.Timestamp;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoCleanup {
    private final JdbcTemplate db;
    private final String origin;

    public VideoCleanup(JdbcTemplate db, @Value("${AWS_CLOUDFRONT_URL:}") String origin) {
        this.db=db;
        this.origin=origin;
    }

    static boolean valid(String asset) {
        if (asset==null || !asset.matches("[1-9][0-9]*_[0-9a-f-]{36}")) return false;
        String uuid=asset.substring(asset.indexOf('_')+1);
        try { return UUID.fromString(uuid).toString().equals(uuid); }
        catch (IllegalArgumentException invalid) { return false; }
    }

    @Transactional
    public void retire(long houseId, String url) {
        String base=origin+"/hls/";
        String end="/index.m3u8";
        if (!origin.startsWith("https://") || url==null || !url.startsWith(base+houseId+"_") || !url.endsWith(end)) return;
        String asset=url.substring(base.length(),url.length()-end.length());
        if (!valid(asset)) return;
        // The owner transaction holds the house row lock for replacement or deletion.
        if (db.queryForObject("select count(*) from video_cleanup where asset=?",Long.class,asset)==0)
            db.update("insert into video_cleanup(asset,due) values (?,?)",asset,Timestamp.from(Instant.now().plusSeconds(900)));
    }

    public void retireAll(long memberId) {
        var rows=db.queryForList("select id, video_url from house where member_id=? and video_url is not null for update",memberId);
        for(var row:rows) retire(((Number)row.get("id")).longValue(),(String)row.get("video_url"));
    }
}
