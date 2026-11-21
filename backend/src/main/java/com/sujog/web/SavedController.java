package com.sujog.web;

import com.sujog.dto.Dtos.SaveUpdateRequest;
import com.sujog.dto.Dtos.SavedView;
import com.sujog.security.AuthUser;
import com.sujog.service.SavedService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/saved")
public class SavedController {

    private final SavedService saved;

    public SavedController(SavedService saved) {
        this.saved = saved;
    }

    @GetMapping
    public List<SavedView> list(@AuthenticationPrincipal AuthUser user) {
        return saved.list(user.id());
    }

    @PutMapping("/{opportunityId}")
    public SavedView save(@PathVariable Long opportunityId, @AuthenticationPrincipal AuthUser user) {
        return saved.save(user.id(), opportunityId);
    }

    @PatchMapping("/{opportunityId}")
    public SavedView update(@PathVariable Long opportunityId, @Valid @RequestBody SaveUpdateRequest req,
                            @AuthenticationPrincipal AuthUser user) {
        return saved.update(user.id(), opportunityId, req);
    }

    @DeleteMapping("/{opportunityId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long opportunityId, @AuthenticationPrincipal AuthUser user) {
        saved.remove(user.id(), opportunityId);
    }
}
