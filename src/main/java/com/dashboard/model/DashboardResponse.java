package com.dashboard.model;

import lombok.Data;
import java.util.List;

@Data
public class DashboardResponse {
    private String startDate;
    private String endDate;
    private List<String> weeks;
    private List<UserStats> users;
    private String error;
}
