package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.domain.*;
import com.hyun.project_roommate.domain.SafetyReport.*;
import com.hyun.project_roommate.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.List;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/safety")
@RequiredArgsConstructor
@Transactional
public class SafetyController {
    private final MemberRepository members;
    private final ChatRoomRepository rooms;
    private final HouseRepository houses;
    private final PostRepository posts;
    private final FreePostRepository freePosts;
    private final ChatBlockRepository blocks;
    private final SafetyReportRepository reports;

    @Value("${APP_REVIEWER_EMAIL:}")
    private String reviewer;

    private static AccessDeniedException forbidden() {
        return new AccessDeniedException("Forbidden");
    }

    private Long peer(Long roomId, Long me) {
        var room = rooms.findById(roomId).orElseThrow(SafetyController::forbidden);
        Long seller = room.getSeller().getId(), buyer = room.getBuyer().getId();
        if (me.equals(seller)) return buyer;
        if (me.equals(buyer)) return seller;
        throw forbidden();
    }

    private boolean canReview(Principal principal) {
        return !reviewer.isBlank() && reviewer.equalsIgnoreCase(principal.getName());
    }

    record Contact(Long id, String name) {}
    record Preferences(boolean reviewer, List<Contact> blocked) {}

    @GetMapping
    @Transactional(readOnly=true)
    public Preferences preferences(Principal principal) {
        var me = members.findByEmail(principal.getName()).orElseThrow();
        var ids = blocks.findByOwnerId(me.getId()).stream().map(ChatBlock::getTargetId).toList();
        return new Preferences(canReview(principal), members.findAllById(ids).stream()
                .map(m -> new Contact(m.getId(), m.getName())).toList());
    }

    @PutMapping("/rooms/{id}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void block(@PathVariable Long id, Principal principal) {
        Long me = members.findLockedByEmail(principal.getName()).orElseThrow().getId();
        Long target = peer(id, me);
        if (!blocks.existsByOwnerIdAndTargetId(me, target)) blocks.save(new ChatBlock(me, target));
    }

    @DeleteMapping("/blocks/{target}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@PathVariable Long target, Principal principal) {
        Long me = members.findLockedByEmail(principal.getName()).orElseThrow().getId();
        blocks.deleteByOwnerIdAndTargetId(me, target);
    }

    @PostMapping("/reports/{kind}/{id}/{reason}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void report(@PathVariable Kind kind, @PathVariable Long id, @PathVariable Reason reason, Principal principal) {
        var user = members.findLockedByEmail(principal.getName()).orElseThrow();
        Long me = user.getId();
        var view = com.hyun.project_roommate.service.Visibility.forUser(user, blocks);
        Long subject = switch(kind) {
            case CHAT -> peer(id, me);
            case HOUSE -> houses.findById(id).filter(view::house).map(h -> h.getWriter().getId()).orElseThrow(SafetyController::forbidden);
            case ROOMMATE -> posts.findById(id).filter(view::post).map(p -> p.getWriter().getId()).orElseThrow(SafetyController::forbidden);
            case FREE -> freePosts.findById(id).filter(view::free).map(p -> p.getWriter().getId()).orElseThrow(SafetyController::forbidden);
        };
        if (me.equals(subject)) throw forbidden();
        if (reports.existsByReporterIdAndKindAndResourceIdAndReviewedAtIsNull(me, kind, id)) return;
        if (reports.countByReporterIdAndCreatedAtAfter(me, LocalDateTime.now(java.time.ZoneOffset.UTC).minusHours(1)) >= 10)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        reports.save(new SafetyReport(me, subject, kind, id, reason));
    }

    private final org.springframework.jdbc.core.JdbcTemplate db;


    private final com.hyun.project_roommate.service.PilotMetrics metrics;
    record NoticeInput(String title,String body) {}
    record NoticeView(long id,String title,String body,boolean published) {}
    record CampusCount(String campus,long members) {}
    record Content(long id,String title,boolean hidden) {}

    private List<NoticeView> announcements(boolean drafts) {
        return db.query("select id,title,body,published from pilot_notice " +
            (drafts ? "" : "where published=true ") + "order by id desc limit 50",
            (r,i)->new NoticeView(r.getLong(1),r.getString(2),r.getString(3),r.getBoolean(4)));
    }

    @GetMapping("/notices")
    public List<NoticeView> notices() { return announcements(false); }

    @PostMapping("/notices")
    public void draft(Principal principal,@RequestBody NoticeInput input) {
        if(!canReview(principal)) throw forbidden();
        if(input.body()==null || input.body().isBlank() || input.body().length()>1000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        com.hyun.project_roommate.service.ListingRules.check(input.title(),input.body());
        db.update("insert into pilot_notice(title,body,published) values(?,?,false)",input.title().strip(),input.body().strip());
    }

    @PutMapping("/notices/{id}")
    public void publish(Principal principal,@PathVariable long id,@RequestParam boolean publish) {
        if(!canReview(principal)) throw forbidden();
        if(db.update("update pilot_notice set published=? where id=?",publish,id)!=1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private String table(String board) {
        return switch(board) {
            case "houses" -> "house";
            case "roommates" -> "post";
            case "free-posts" -> "free_post";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        };
    }

    @GetMapping("/operations")
    public java.util.Map<String,Object> operations(Principal principal,
        @RequestParam(defaultValue="free-posts") String board,@RequestParam(defaultValue="0") int page) {
        if(!canReview(principal)) throw forbidden();
        if(page<0 || page>100000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var campuses=db.query("select campus,count(*) from member where provider <> 'deleted' and campus_verified_until>current_timestamp and suspended=false and gender is not null group by campus order by count(*) desc",
            (r,i)->new CampusCount(r.getString(1),r.getLong(2)));
        var content=db.query("select id,title,hidden from "+table(board)+" order by id desc limit 10 offset ?",
            (r,i)->new Content(r.getLong(1),r.getString(2),r.getBoolean(3)),page*10);
        return java.util.Map.of("metrics",metrics.snapshot(),"campuses",campuses,"content",content,"notices",announcements(true));
    }

    @PutMapping("/content/{board}/{id}")
    public void moderate(Principal principal,@PathVariable String board,@PathVariable long id,@RequestParam boolean hide) {
        if(!canReview(principal)) throw forbidden();
        if(db.update("update "+table(board)+" set hidden=? where id=?",hide,id)!=1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly=true)
    public java.util.Map<String,Long> dashboard(Principal principal) {
        if (!canReview(principal)) throw forbidden();
        return java.util.Map.of(
          "members", db.queryForObject("select count(*) from member where provider <> 'deleted' and campus_verified_until>current_timestamp and suspended=false and gender is not null",Long.class),
          "pending", db.queryForObject("select count(*) from safety_report where reviewed_at is null",Long.class),
          "fraud", db.queryForObject("select count(*) from safety_report where reviewed_at is null and reason='FRAUD'",Long.class),
          "hidden", db.queryForObject("select count(*) from house where hidden=true",Long.class),
          "cleanup", db.queryForObject("select count(*) from video_cleanup",Long.class),
          "suspended", db.queryForObject("select count(*) from member where suspended=true",Long.class));
    }

    record Flagged(Long id,String title,boolean hidden) {}
    @GetMapping("/flagged")
    @Transactional(readOnly=true)
    public java.util.List<Flagged> flagged(Principal principal) {
        if (!canReview(principal)) throw forbidden();
        return db.query("""
          select id,title,hidden from house where hidden=true or id in
          (select resource_id from safety_report where kind='HOUSE' and reviewed_at is null)
          order by hidden desc,id desc
          """,(r,i)->new Flagged(r.getLong(1),r.getString(2),r.getBoolean(3)));
    }

    @PutMapping("/flagged/{id}")
    public void moderate(@PathVariable Long id, @RequestParam boolean hide, Principal principal) {
        if (!canReview(principal)) throw forbidden();
        var house = houses.findLockedById(id).orElseThrow(SafetyController::forbidden);
        var operator=members.findByEmail(principal.getName()).orElseThrow();
        if (house.getWriter().getId().equals(operator.getId())) throw forbidden();
        if (hide && db.queryForObject("select count(*) from safety_report where resource_id=? and kind='HOUSE' and reviewed_at is null and reporter_id<>?",Long.class,id,operator.getId())==0)
            throw forbidden();
        house.moderate(hide);
    }

    record Pending(Long id, Kind kind, Long resourceId, Long subjectId, Reason reason, LocalDateTime createdAt) {}

    @GetMapping("/reports")
    @Transactional(readOnly=true)
    public List<Pending> pending(Principal principal) {
        if (!canReview(principal)) throw forbidden();
        return reports.findTop50ByReviewedAtIsNullOrderByIdAsc().stream()
                .map(r -> new Pending(r.getId(), r.getKind(), r.getResourceId(), r.getSubjectId(), r.getReason(), r.getCreatedAt())).toList();
    }

    record Restriction(Long memberId, String reason, LocalDateTime since) {}

    @GetMapping("/suspensions")
    @Transactional(readOnly=true)
    public List<Restriction> suspended(Principal principal) {
        if (!canReview(principal)) throw forbidden();
        return members.findBySuspendedTrueOrderByIdAsc().stream()
                .map(m -> new Restriction(m.getId(), m.getSuspensionReason(), m.getSuspendedAt())).toList();
    }

    @PutMapping("/reports/{id}/suspend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suspend(@PathVariable Long id, Principal principal) {
        if (!canReview(principal)) throw forbidden();
        var operator = members.findLockedByEmail(principal.getName()).orElseThrow();
        var report = reports.findById(id).orElseThrow(SafetyController::forbidden);
        if (operator.getId().equals(report.getSubjectId()) || operator.getId().equals(report.getReporterId()))
            throw forbidden();
        var subject = members.findLockedById(report.getSubjectId()).orElseThrow(SafetyController::forbidden);
        if (report.getReviewedAt() != null || subject.isSuspended() || "deleted".equals(subject.getProvider()))
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        subject.restrict(operator.getId(), report.getReason().name());
        report.review(operator.getId());
    }

    @DeleteMapping("/suspensions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@PathVariable Long id, Principal principal) {
        if (!canReview(principal)) throw forbidden();
        var operator = members.findLockedByEmail(principal.getName()).orElseThrow();
        if (operator.getId().equals(id)) throw forbidden();
        var subject = members.findLockedById(id).orElseThrow(SafetyController::forbidden);
        if (subject.isSuspended()) subject.restrict(operator.getId(), null);
    }

    @PutMapping("/reports/{id}/review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(@PathVariable Long id, Principal principal) {
        if (!canReview(principal)) throw forbidden();
        var user = members.findLockedByEmail(principal.getName()).orElseThrow();
        var report = reports.findById(id).orElseThrow(SafetyController::forbidden);
        if (user.getId().equals(report.getSubjectId()) || user.getId().equals(report.getReporterId())) throw forbidden();
        report.review(user.getId());
    }
}
