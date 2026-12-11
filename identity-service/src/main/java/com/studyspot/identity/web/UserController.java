package com.studyspot.identity.web;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.studyspot.common.security.AuthenticatedUser;
import com.studyspot.identity.application.UserService;
import com.studyspot.identity.domain.Role;
import com.studyspot.identity.web.dto.ChangeRolesRequest;
import com.studyspot.identity.web.dto.PageResponse;
import com.studyspot.identity.web.dto.UserResponse;
import com.studyspot.identity.web.mapper.UserMapper;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Own profile and user administration")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private static final Set<String> SORTABLE =
            Set.of("id", "email", "fullName", "createdAt");

    private final UserService userService;
    private final UserMapper mapper;

    public UserController(UserService userService, UserMapper mapper) {
        this.userService = userService;
        this.mapper = mapper;
    }

    @GetMapping("/me")
    @Operation(summary = "Own profile (any logged-in user)")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(userService.get(AuthenticatedUser.from(jwt).id()));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Paged search by role, email part and active flag (ADMIN)")
    public PageResponse<UserResponse> search(
            @RequestParam(name = "role", required = false) Role role,
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "active", required = false) Boolean active,
            @PageableDefault(size = 20, sort = "email") Pageable pageable) {
        return PageResponse.of(
                userService.search(role, email, active, safeSort(pageable))
                        .map(mapper::toResponse)
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "One user (ADMIN)")
    public UserResponse get(@PathVariable("id") UUID id) {
        return mapper.toResponse(userService.get(id));
    }

    @PatchMapping("/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Replace the user's roles (ADMIN)")
    public UserResponse changeRoles(
            @PathVariable("id") UUID id,
            @Valid @RequestBody ChangeRolesRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(
                userService.changeRoles(id, request.roles(), AuthenticatedUser.from(jwt).id())
        );
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Deactivate an account (ADMIN)")
    public UserResponse deactivate(
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(
                userService.deactivate(id, AuthenticatedUser.from(jwt).id())
        );
    }

    private static Pageable safeSort(Pageable pageable) {
        Sort sort = Sort.by(pageable.getSort().stream()
                .filter(order -> SORTABLE.contains(order.getProperty()))
                .toList());

        if (sort.isUnsorted()) {
            sort = Sort.by("email");
        }

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
