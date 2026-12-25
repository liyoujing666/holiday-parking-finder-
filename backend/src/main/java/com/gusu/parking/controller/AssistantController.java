package com.gusu.parking.controller;

import com.gusu.parking.common.ApiResponse;
import com.gusu.parking.dto.AssistantRequest;
import com.gusu.parking.dto.AssistantResponse;
import com.gusu.parking.service.AssistantService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant")
public class AssistantController {
    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/interpret")
    public ApiResponse<AssistantResponse> interpret(@Valid @RequestBody AssistantRequest request) {
        return ApiResponse.ok(assistantService.interpret(request));
    }
}
