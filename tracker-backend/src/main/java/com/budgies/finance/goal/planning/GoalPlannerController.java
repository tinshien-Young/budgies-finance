package com.budgies.finance.goal.planning;

import com.budgies.finance.auth.service.SessionAuthentication;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/goals")
public class GoalPlannerController {
    private final SessionAuthentication auth;
    private final GoalPlannerService planner;

    public GoalPlannerController(SessionAuthentication auth, GoalPlannerService planner) {
        this.auth = auth;
        this.planner = planner;
    }

    @PostMapping("/{goalId}/plan")
    public ResponseEntity<GoalPlanResponse> plan(@PathVariable UUID goalId, @Valid @RequestBody GoalPlanRequest body,
                                                HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(planner.plan(auth.requireUserId(request), goalId, body));
    }
}
