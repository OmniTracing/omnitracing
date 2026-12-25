package io.omnitracing.observation.observequeryservice.controller;

import io.omnitracing.observation.observequeryservice.model.ApiResponse;
import io.omnitracing.observation.observequeryservice.service.IncidentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Incident detail query controller (CMDB/CloudCenter event endpoint removed).
 */
@RestController
@RequestMapping("/api/incident")
@RequiredArgsConstructor
public class IncidentController {

    private final IncidentService incidentService;

    @GetMapping("/info/{incidentId}")
    public ApiResponse<Object> getIncidentInfo(@PathVariable String incidentId) {
        return ApiResponse.success(incidentService.getIncidentInfo(incidentId));
    }
}
