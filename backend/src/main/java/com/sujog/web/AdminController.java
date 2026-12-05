package com.sujog.web;

import com.sujog.dto.Dtos.AdminStats;
import com.sujog.dto.Dtos.EnabledUpdateRequest;
import com.sujog.dto.Dtos.PageView;
import com.sujog.dto.Dtos.RoleUpdateRequest;
import com.sujog.dto.Dtos.UserView;
import com.sujog.security.AuthUser;
import com.sujog.service.AdminService;
import com.sujog.service.MaintenanceService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService admin;
    private final MaintenanceService maintenance;

    public AdminController(AdminService admin, MaintenanceService maintenance) {
        this.admin = admin;
        this.maintenance = maintenance;
    }

    @GetMapping("/stats")
    public AdminStats stats() {
        return admin.stats();
    }

    @GetMapping("/users")
    public PageView<UserView> users(@RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "50") int size) {
        return admin.users(page, size);
    }

    @PatchMapping("/users/{id}/role")
    public UserView role(@PathVariable Long id, @Valid @RequestBody RoleUpdateRequest req,
                         @AuthenticationPrincipal AuthUser actor) {
        return admin.changeRole(id, req.role(), actor);
    }

    @PatchMapping("/users/{id}/enabled")
    public UserView enabled(@PathVariable Long id, @RequestBody EnabledUpdateRequest req,
                            @AuthenticationPrincipal AuthUser actor) {
        return admin.setEnabled(id, req.enabled(), actor);
    }

    @PostMapping("/maintenance/run")
    public MaintenanceService.Report runMaintenance() {
        return maintenance.runDaily();
    }
}
