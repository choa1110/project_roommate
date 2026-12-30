package com.hyun.project_roommate.domain;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class Habits {
    private static final List<Set<String>> GROUPS = List.of(
        Set.of("아침형", "저녁형"),
        Set.of("23시 전 취침", "23~01시 취침", "01시 이후 취침"),
        Set.of("07시 전 기상", "07~09시 기상", "09시 이후 기상"),
        Set.of("청소 분담", "청소 각자"),
        Set.of("매일 청소", "주 2~3회 청소", "주 1회 청소"),
        Set.of("조용한 생활", "생활 소음 괜찮음", "밤에만 조용히"),
        Set.of("친구 초대 가능", "친구 초대 자제", "월 1~2회 초대", "주 1회 이상 초대"),
        Set.of("생활비 10만원 이하", "생활비 10만원 초과~20만원", "생활비 20만원 초과"));
    private Habits() {}
    public static String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        if (value.length() > 200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var tags = new LinkedHashSet<>(Arrays.asList(value.split(",")));
        for (var group : GROUPS)
            if (tags.stream().filter(group::contains).count() > 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        if (tags.stream().anyMatch(t -> GROUPS.stream().noneMatch(g -> g.contains(t)))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return String.join(",", tags);
    }
}
