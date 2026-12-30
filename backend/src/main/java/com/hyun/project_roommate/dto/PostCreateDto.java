package com.hyun.project_roommate.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class PostCreateDto {
    private String lifestyle;
    private String title;
    private String content;
    private String campus;
    private int rent;
    private int deposit;
//    private String postType;
    private String location;
    private String moveInDate;
    private Boolean smokingOk;
}
