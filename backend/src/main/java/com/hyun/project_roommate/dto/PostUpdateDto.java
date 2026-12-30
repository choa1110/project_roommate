package com.hyun.project_roommate.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class PostUpdateDto {
    private String lifestyle;
    private String title;
    private String content;
    private int rent;
    private int deposit;
    private String location;
    private String moveInDate;
    private Boolean smokingOk;
}
