package com.studyspot.identity.web.dto;

import java.util.Set;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import com.studyspot.identity.domain.Role;

public record ChangeRolesRequest(@NotEmpty Set<@NotNull Role> roles) {
}
