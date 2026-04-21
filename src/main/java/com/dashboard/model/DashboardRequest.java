package com.dashboard.model;

import lombok.Data;
import java.util.List;

@Data
public class DashboardRequest {
    private String token;
    private List<String> repos;
    private List<String> users;
}
