package com.dashboard.model;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class WeeklyCommit {
    private String weekStart;
    private int count;
}
