package com.dashboard.controller;

import com.dashboard.model.DashboardRequest;
import com.dashboard.model.DashboardResponse;
import com.dashboard.service.GithubService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class DashboardController {

    @Autowired
    private GithubService githubService;

    @PostMapping("/dashboard")
    public DashboardResponse getDashboard(@RequestBody DashboardRequest request) {
        return githubService.buildDashboard(request.getToken(), request.getRepos(), request.getUsers());
    }
}
