package com.hyun.project_roommate.dto;

import com.hyun.project_roommate.domain.Gender;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class MemberUpdateDto {
    private Gender gender;
}