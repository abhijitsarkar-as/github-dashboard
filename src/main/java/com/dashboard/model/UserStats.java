package com.dashboard.model;

import lombok.Data;
import java.util.List;

@Data
public class UserStats {
    private String username;
    private List<WeeklyCommit> weeklyCommits;
    private int totalCommits;
    private int reviewComments;
}
