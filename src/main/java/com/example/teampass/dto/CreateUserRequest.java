package com.example.teampass.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateUserRequest (

    @NotBlank @Email String email,
    @NotBlank String password,

    @NotBlank String name,
    @NotBlank String surname,
    @NotBlank String personId,
    String description,

    @NotNull Long departmentId

) {}
