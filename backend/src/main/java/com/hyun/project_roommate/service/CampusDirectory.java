package com.hyun.project_roommate.service;

import java.net.URI;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
public class CampusDirectory implements ApplicationRunner {
    private final JdbcTemplate db;
    private final CampusVerification verification;

    public CampusDirectory(JdbcTemplate db, CampusVerification verification) {
        this.db = db;
        this.verification = verification;
    }

    private List<String> lines(String file) throws Exception {
        return new ClassPathResource("campus/"+file+".tsv").getContentAsString(java.nio.charset.StandardCharsets.UTF_8)
            .lines().filter(s -> !s.isBlank()).toList();
    }

    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        var names = new HashSet<>(schools());
        // Load all keys, including disabled domains. Never re-enable an admin decision on restart.
        var domains = new HashSet<>(db.queryForList("select domain from campus_domain", String.class));
        var reviews = new HashSet<>(db.queryForList("select school from campus_review", String.class));
        for (String line : lines("catalog")) {
            String name = line.split("\t")[0];
            if (names.add(name)) addSchool(name);
        }
        for (String line : lines("verified")) {
            String[] record = line.split("\t");
            if (names.add(record[0])) addSchool(record[0]);
            if (domains.add(record[1])) addDomain(record[0], record[1], record[2]);
        }
        // Research snapshots are separate from the effective allowlist.
        for (String line : lines("review")) {
            String[] fields = line.split("\t");
            if (!reviews.add(fields[0])) continue;
            db.update("""
                insert into campus_review(school, finding, evidence, shared_school, reviewed_on)
                select ?,?,?,?,date '2026-12-18'
                where not exists (select 1 from campus_review where school=?)
                """,fields[0],fields[1],"-".equals(fields[2])?null:fields[2],
                "-".equals(fields[3])?null:fields[3],fields[0]);
        }
        // Fresh databases seed review rows after migrations, existing ones use V9.
        db.update("update campus_review set reviewed_on=date '2026-12-21' where school in ('한동대학교','동의대학교') and finding='SUPPORTED' and reviewed_on < date '2026-12-21'");
        verification.configured().forEach((domain, school) -> {
            if (names.add(school)) addSchool(school);
            if (domains.add(domain)) addDomain(school, domain, "configuration");
        });
    }

    private void addSchool(String name) {
        db.update("insert into campus_school(school) select ? where not exists (select 1 from campus_school where school=?)", name,name);
    }

    private void insert(String school, String domain, String evidence) {
        addSchool(school);
        addDomain(school,domain,evidence);
    }

    private void addDomain(String school, String domain, String evidence) {
        db.update("""
            insert into campus_domain(school,domain,evidence,enabled)
            select ?,?,?,true where not exists (select 1 from campus_domain where domain=?)
            """,school,domain,evidence,domain);
    }

    public record Entry(String school, String domain, String evidence, boolean enabled) {}

    public List<String> schools() {
        return db.queryForList("select school from campus_school order by school",String.class);
    }

    public List<Entry> entries(boolean all) {
        return db.query("select * from campus_domain "+(all?"":"where enabled=true")+" order by domain",
            (r,i) -> new Entry(r.getString("school"),r.getString("domain"),r.getString("evidence"),r.getBoolean("enabled")));
    }

    public List<String> domains(String school) {
        return db.queryForList("select domain from campus_domain where school=? and enabled=true order by domain",String.class,school);
    }

    public List<String> pending() {
        return db.queryForList("select distinct school from campus_suggestion order by school",String.class);
    }

    private void validate(String name) {
        if (name == null || !name.matches("[가-힣a-zA-Z0-9 ().·_-]{2,100}") || !name.equals(name.strip()))
            throw new ResponseStatusException(BAD_REQUEST);
    }

    @Transactional
    public void suggest(long id, String name) {
        validate(name);
        db.update("delete from campus_suggestion where member_id=?",id);
        db.update("insert into campus_suggestion values (?,?)",id,name);
    }

    @Transactional
    public void manage(Entry entry) {
        validate(entry.school());
        String domain = entry.domain();
        if (domain == null || domain.length()>253 || !domain.matches("([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?[.])+[a-z]{2,63}"))
            throw new ResponseStatusException(BAD_REQUEST);
        var existing = db.queryForList("select school from campus_domain where domain=? for update",String.class,domain);
        if (!existing.isEmpty() && !entry.school().equals(existing.get(0))) throw new ResponseStatusException(CONFLICT);
        if (entry.enabled()) {
            try {
                URI uri = URI.create(Objects.requireNonNull(entry.evidence()));
                if (!"https".equals(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null || entry.evidence().length()>2048)
                    throw new IllegalArgumentException();
            } catch (IllegalArgumentException | NullPointerException e) { throw new ResponseStatusException(BAD_REQUEST); }
            if (existing.isEmpty()) insert(entry.school(),domain,entry.evidence());
            else db.update("update campus_domain set enabled=true,evidence=? where domain=?",entry.evidence(),domain);
        } else {
            db.update("update campus_domain set enabled=false where domain=?",domain);
            db.update("update member set campus_verified_until=null,campus_email_hash=null,campus_domain=null where campus_domain=?",domain);
        }
        db.update("delete from campus_suggestion where school=?",entry.school());
    }
}
