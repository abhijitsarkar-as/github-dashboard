package com.dashboard.service;

import com.dashboard.model.DashboardResponse;
import com.dashboard.model.UserStats;
import com.dashboard.model.WeeklyCommit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
public class GithubService {

    private static final String GITHUB_API = "https://api.github.com";
    private final RestTemplate restTemplate = new RestTemplate();

    public DashboardResponse buildDashboard(String token, List<String> repos, List<String> users) {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusMonths(6);
        List<String> weeks = generateWeeks(startDate, endDate);

        List<UserStats> userStatsList = new ArrayList<>();

        for (String user : users) {
            Map<String, Integer> weeklyMap = new LinkedHashMap<>();
            weeks.forEach(w -> weeklyMap.put(w, 0));
            int totalReviewComments = 0;

            for (String repo : repos) {
                List<LocalDate> commitDates = fetchCommitDates(repo.trim(), user.trim(), startDate, endDate, token);
                for (LocalDate date : commitDates) {
                    String week = getWeekStart(date);
                    weeklyMap.merge(week, 1, Integer::sum);
                }
                totalReviewComments += fetchReviewCommentCount(repo.trim(), user.trim(), startDate, endDate, token);
            }

            List<WeeklyCommit> weeklyCommits = new ArrayList<>();
            weeklyMap.forEach((week, count) -> weeklyCommits.add(new WeeklyCommit(week, count)));

            UserStats stats = new UserStats();
            stats.setUsername(user.trim());
            stats.setWeeklyCommits(weeklyCommits);
            stats.setTotalCommits(weeklyCommits.stream().mapToInt(WeeklyCommit::getCount).sum());
            stats.setReviewComments(totalReviewComments);
            userStatsList.add(stats);
        }

        DashboardResponse response = new DashboardResponse();
        response.setStartDate(startDate.toString());
        response.setEndDate(endDate.toString());
        response.setWeeks(weeks);
        response.setUsers(userStatsList);
        return response;
    }

    @SuppressWarnings("unchecked")
    private List<LocalDate> fetchCommitDates(String repo, String author, LocalDate since, LocalDate until, String token) {
        List<LocalDate> dates = new ArrayList<>();
        int page = 1;
        String sinceStr = since.atStartOfDay(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        String untilStr = until.plusDays(1).atStartOfDay(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        while (true) {
            String url = String.format(
                "%s/repos/%s/commits?author=%s&since=%s&until=%s&per_page=100&page=%d",
                GITHUB_API, repo, author, sinceStr, untilStr, page
            );
            try {
                ResponseEntity<List> response = restTemplate.exchange(
                    url, HttpMethod.GET, buildEntity(token), List.class
                );
                List<Map<String, Object>> body = response.getBody();
                if (body == null || body.isEmpty()) break;

                for (Map<String, Object> commitObj : body) {
                    try {
                        Map<String, Object> commit = (Map<String, Object>) commitObj.get("commit");
                        Map<String, Object> commitAuthor = (Map<String, Object>) commit.get("author");
                        String dateStr = (String) commitAuthor.get("date");
                        dates.add(LocalDate.parse(dateStr.substring(0, 10)));
                    } catch (Exception e) {
                        log.warn("Failed to parse commit date in {}: {}", repo, e.getMessage());
                    }
                }

                if (body.size() < 100) break;
                page++;
            } catch (HttpClientErrorException e) {
                log.warn("HTTP {} fetching commits for {}/{}: {}", e.getStatusCode(), repo, author, e.getMessage());
                break;
            } catch (Exception e) {
                log.error("Unexpected error fetching commits for {}/{}: {}", repo, author, e.getMessage());
                break;
            }
        }
        return dates;
    }

    @SuppressWarnings("unchecked")
    private int fetchReviewCommentCount(String repo, String user, LocalDate since, LocalDate until, String token) {
        int count = 0;
        int page = 1;
        String sinceStr = since.atStartOfDay(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        while (true) {
            String url = String.format(
                "%s/repos/%s/pulls/comments?since=%s&per_page=100&page=%d",
                GITHUB_API, repo, sinceStr, page
            );
            try {
                ResponseEntity<List> response = restTemplate.exchange(
                    url, HttpMethod.GET, buildEntity(token), List.class
                );
                List<Map<String, Object>> body = response.getBody();
                if (body == null || body.isEmpty()) break;

                for (Map<String, Object> comment : body) {
                    try {
                        Map<String, Object> commentUser = (Map<String, Object>) comment.get("user");
                        if (commentUser == null) continue;
                        String login = (String) commentUser.get("login");
                        String createdAt = (String) comment.get("created_at");
                        LocalDate commentDate = LocalDate.parse(createdAt.substring(0, 10));
                        if (user.equalsIgnoreCase(login) && !commentDate.isAfter(until)) {
                            count++;
                        }
                    } catch (Exception e) {
                        log.warn("Failed to parse review comment in {}: {}", repo, e.getMessage());
                    }
                }

                if (body.size() < 100) break;
                page++;
            } catch (HttpClientErrorException e) {
                log.warn("HTTP {} fetching review comments for {}: {}", e.getStatusCode(), repo, e.getMessage());
                break;
            } catch (Exception e) {
                log.error("Unexpected error fetching review comments for {}: {}", repo, e.getMessage());
                break;
            }
        }
        return count;
    }

    private HttpEntity<?> buildEntity(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        headers.set("Accept", "application/vnd.github.v3+json");
        return new HttpEntity<>(headers);
    }

    private List<String> generateWeeks(LocalDate start, LocalDate end) {
        List<String> weeks = new ArrayList<>();
        LocalDate current = start.with(DayOfWeek.MONDAY);
        while (!current.isAfter(end)) {
            weeks.add(current.toString());
            current = current.plusWeeks(1);
        }
        return weeks;
    }

    private String getWeekStart(LocalDate date) {
        return date.with(DayOfWeek.MONDAY).toString();
    }
}
