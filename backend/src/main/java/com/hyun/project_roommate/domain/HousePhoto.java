package com.hyun.project_roommate.domain;

import jakarta.persistence.*;

@Entity
public class HousePhoto {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, columnDefinition="bytea")
    private byte[] pixels;
    protected HousePhoto() {}
    public HousePhoto(byte[] pixels) { this.pixels = pixels; }
    public String encoded() { return java.util.Base64.getEncoder().encodeToString(pixels); }
}
