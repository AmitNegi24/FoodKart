package com.foodkart.auth_service.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserProfileDTO {

    private Long id;
    private String name;
    private String email;
    private String role;
    private boolean active;
}