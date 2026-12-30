package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.service.BetaAccess;
import java.security.Principal;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("staging")
public class StagingWebController {
    private final BetaAccess access;

    public StagingWebController(BetaAccess access) {
        this.access = access;
    }

    // Do not start an OAuth round trip during a cold boot or a partial deployment.
    @GetMapping("/login/ready")
    public ResponseEntity<Void> ready() {
        int status = new ClassPathResource("private-web/app.js").exists() ? 204 : 503;
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping(value = "/api/staging/app", produces = "application/javascript")
    public ResponseEntity<ClassPathResource> app(Principal user) {
        if (user == null || !access.allows(user.getName())) return ResponseEntity.status(403).build();
        var script = new ClassPathResource("private-web/app.js");
        if (!script.exists()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(script);
    }
}
