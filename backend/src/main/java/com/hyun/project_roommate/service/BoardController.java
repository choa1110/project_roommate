package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.*;
import com.hyun.project_roommate.repository.*;
import jakarta.persistence.*;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/boards")
@Transactional
public class BoardController {
    private final WriteGuard guard;
    private final EntityManager db;
    private final MemberRepository members;
    private final ChatBlockRepository blocks;

    public BoardController(EntityManager db, MemberRepository members, ChatBlockRepository blocks,WriteGuard guard) {
        this.guard=guard;
        this.db=db;
        this.members=members;
        this.blocks=blocks;
    }

    public record Notice(String key,String board,long id,String title,String kind) {}

    @GetMapping("/inbox")
    @Transactional(readOnly=true)
    public List<Notice> inbox(Principal user) {
        var view=scope(user,false);
        var notices=new ArrayList<Notice>();
        // Do not return comment text or the identity of people who liked a post.
        var rows=db.createQuery("""
            select a from BoardActivity a join fetch a.author
            left join fetch a.free f left join fetch a.post p left join fetch a.house h
            where (f.writer=:me or p.writer=:me or h.writer=:me) and a.author<>:me
            order by a.id desc
            """,BoardActivity.class).setParameter("me",view.viewer()).setMaxResults(100).getResultList();
        for(var a:rows) {
            if(!view.visible(a.author,view.viewer().getCampus()))continue;
            String key="activity-"+a.id;
            String kind=a.body==null?"like":"comment";
            if(a.free!=null && view.free(a.free))
                notices.add(new Notice(key,"free-posts",a.free.getId(),a.free.getTitle(),kind));
            if(a.post!=null && view.post(a.post) && view.viewer().getGender()==a.author.getGender())
                notices.add(new Notice(key,"roommates",a.post.getId(),a.post.getTitle(),kind));
            if(a.house!=null && view.house(a.house))
                notices.add(new Notice(key,"houses",a.house.getId(),a.house.getTitle(),kind));
        }
        for(var l:db.createQuery("select l from HouseLike l join fetch l.house h join fetch l.member where h.writer=:me and l.member<>:me order by l.id desc",HouseLike.class)
                .setParameter("me",view.viewer()).setMaxResults(50).getResultList()) {
            if(view.house(l.getHouse()) && view.visible(l.getMember(),view.viewer().getCampus()))
                notices.add(new Notice("favorite-"+l.getId(),"houses",l.getHouse().getId(),l.getHouse().getTitle(),"like"));
        }
        return notices;
    }

    public record Reply(long id,String name,String body,boolean mine) {}
    public record Counts(int likes,int comments,boolean liked) {}
    public record ThreadView(Counts counts,List<Reply> replies) {}
    public record Input(String body) {
        @Override public String toString() { return "Comment[redacted]"; }
    }
    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
    private Visibility scope(Principal user, boolean write) {
        var m = write ? members.findLockedByEmail(user.getName()) : members.findByEmail(user.getName());
        return Visibility.forUser(m.orElseThrow(BoardController::missing),blocks);
    }
    private static String field(String board) {
        return switch(board) {
            case "free-posts" -> "free";
            case "roommates" -> "post";
            case "houses" -> "house";
            default -> throw missing();
        };
    }
    private BoardActivity target(String board,long id,Visibility scope) {
        var row = new BoardActivity();
        row.author=scope.viewer();
        switch (field(board)) {
            case "free" -> {
                row.free=db.find(FreePost.class,id);
                Visibility.require(row.free!=null && scope.free(row.free));
            }
            case "post" -> {
                row.post=db.find(Post.class,id);
                Visibility.require(row.post!=null && scope.post(row.post));
            }
            case "house" -> {
                row.house=db.find(House.class,id);
                Visibility.require(row.house!=null && scope.house(row.house));
            }
        }
        return row;
    }
    private Long parent(BoardActivity a) {
        return a.free!=null?a.free.getId():a.post!=null?a.post.getId():a.house.getId();
    }
    private List<BoardActivity> visible(String board,Set<Long> ids,Visibility scope) {
        // The only query fragment is selected from the three fixed entity fields above.
        var rows=db.createQuery("select a from BoardActivity a join fetch a.author where a."+
                field(board)+".id in :ids order by a.id",BoardActivity.class)
                .setParameter("ids",ids).getResultList();
        return rows.stream().filter(a->scope.visible(a.author,scope.viewer().getCampus())).toList();
    }
    private Counts counts(List<BoardActivity> rows,Member viewer) {
        int likes=0;
        boolean mine=false;
        for (var a:rows) if (Boolean.TRUE.equals(a.liked)) {
            likes++;
            if (a.author.getId().equals(viewer.getId())) mine=true;
        }
        return new Counts(likes,rows.size()-likes,mine);
    }

    @GetMapping("/{board}/counts")
    @Transactional(readOnly=true)
    public Map<Long,Counts> batch(@PathVariable String board,@RequestParam Set<Long> ids,Principal user) {
        if (ids.isEmpty() || ids.size()>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var scope=scope(user,false);
        var grouped=visible(board,ids,scope).stream().collect(java.util.stream.Collectors.groupingBy(this::parent));
        Map<Long,Counts> result=new HashMap<>();
        for (var entry:grouped.entrySet()) {
            try { target(board,entry.getKey(),scope); }
            catch (ResponseStatusException unavailable) { continue; }
            result.put(entry.getKey(),counts(entry.getValue(),scope.viewer()));
        }
        return result;
    }

    @GetMapping("/{board}/{id}")
    @Transactional(readOnly=true)
    public ThreadView thread(@PathVariable String board,@PathVariable long id,Principal user) {
        var scope=scope(user,false);
        target(board,id,scope);
        var rows=visible(board,Set.of(id),scope);
        return new ThreadView(counts(rows,scope.viewer()),rows.stream().filter(a->a.body!=null)
                .map(a->new Reply(a.id,a.author.getName(),a.body,a.author.getId().equals(scope.viewer().getId())))
                .toList());
    }

    @PostMapping("/{board}/{id}/comments")
    public void comment(@PathVariable String board,@PathVariable long id,@RequestBody Input input,Principal user) {
        if (input.body()==null || input.body().isBlank() || input.body().length()>500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        ListingRules.rejectContact(input.body());
        var row=target(board,id,scope(user,true));
        guard.check(row.author.getId(),"reply",board,id,input.body());
        row.body=input.body().strip();
        db.persist(row);
    }

    @DeleteMapping("/{board}/{id}/comments/{comment}")
    public void remove(@PathVariable String board,@PathVariable long id,@PathVariable long comment,Principal user) {
        var scope=scope(user,true);
        target(board,id,scope);
        int deleted=db.createQuery("delete from BoardActivity a where a.id=:comment and a.author=:me and a."+
                field(board)+".id=:id and a.body is not null")
                .setParameter("comment",comment).setParameter("me",scope.viewer()).setParameter("id",id).executeUpdate();
        if (deleted!=1) throw missing();
    }

    @PutMapping("/{board}/{id}/like")
    public void like(@PathVariable String board,@PathVariable long id,@RequestParam boolean active,Principal user) {
        if (board.equals("houses")) throw missing(); // Existing house favorites are authoritative.
        var row=target(board,id,scope(user,true));
        guard.check(row.author.getId(),"like",board,id);
        var prior=db.createQuery("select a from BoardActivity a where a.author=:me and a."+
                field(board)+".id=:id and a.liked=true",BoardActivity.class)
                .setParameter("me",row.author).setParameter("id",id).getResultList();
        if (active && prior.isEmpty()) {
            row.liked=true;
            db.persist(row);
        } else if (!active) prior.forEach(db::remove);
    }
}
