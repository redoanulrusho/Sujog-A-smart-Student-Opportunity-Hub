package com.sujog.web;

import com.sujog.dto.Dtos.Overview;
import com.sujog.service.OpportunityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/meta")
public class MetaController {

    private final OpportunityService opportunities;

    public MetaController(OpportunityService opportunities) {
        this.opportunities = opportunities;
    }

    @GetMapping("/overview")
    public Overview overview() {
        return opportunities.overview();
    }
}
