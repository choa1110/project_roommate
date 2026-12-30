package com.hyun.project_roommate.dto;

import com.hyun.project_roommate.domain.Gender;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProfileUpdateRequestDto {
    @jakarta.validation.constraints.NotNull
    private Gender gender;
    @jakarta.validation.constraints.Size(min=1,max=24)
    private String nickname;
    @jakarta.validation.constraints.NotBlank
    @jakarta.validation.constraints.Size(max = 100)
    private String campus;
}