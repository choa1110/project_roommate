package com.hyun.project_roommate.service;

import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class ListingRules {
    private static final Pattern PRIVATE = Pattern.compile(
        "(?i)(?<!\\d)01[016789][\\s.-]?\\d{3,4}[\\s.-]?\\d{4}(?!\\d)|[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}|(?<!\\d)\\d{6}[- ]?[1-8]\\d{6}(?!\\d)");
    public static void check(String title, String content, String... extra) {
        if (title == null || title.isBlank() || title.length()>120 || (content!=null && content.length()>5000))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        rejectContact(title);
        rejectContact(content);
        for (String s : extra) {
            if (s!=null && s.length()>200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            rejectContact(s);
        }
    }
    public static void rejectContact(String value) {
        if (value != null && PRIVATE.matcher(value).find()) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY);
    }
    public static void money(Integer rent, Integer deposit) {
        if ((rent!=null && rent<0) || (deposit!=null && deposit<0))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
}
