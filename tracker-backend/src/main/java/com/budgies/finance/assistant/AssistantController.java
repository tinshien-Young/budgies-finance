package com.budgies.finance.assistant;

import com.budgies.finance.auth.service.SessionAuthentication;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/assistant")
public class AssistantController {
    private final SessionAuthentication auth;
    private final AssistantService assistant;

    public AssistantController(SessionAuthentication auth, AssistantService assistant) {
        this.auth = auth;
        this.assistant = assistant;
    }

    @PostMapping("/ask")
    public ResponseEntity<AssistantResponse> ask(@Valid @RequestBody AssistantRequest body, HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(assistant.answer(auth.requireUserId(request), body));
    }
}
