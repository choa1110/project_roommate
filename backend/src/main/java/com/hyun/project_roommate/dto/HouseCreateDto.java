package com.hyun.project_roommate.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class HouseCreateDto {
    private String photo;
    private String title;
    private String description;
    private String houseType;
    private Integer rent;
    private Integer deposit;
    private String address;
    private Double area;
    private Integer rooms;
    private String availableFrom;
}