package com.sujog.adapter.github;

import com.fasterxml.jackson.databind.JsonNode;
import com.sujog.config.AppProperties;
import com.sujog.web.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class GithubRestAdapter implements GithubClient {

    private static final Pattern REPO = Pattern.compile("^([\\w.-]+)/([\\w.-]+)$");
    private static final Pattern LANGUAGE = Pattern.compile("^[A-Za-z0-9+#.-]{1,30}$");
    private static final List<String> BEGINNER_LABELS = List.of("good first issue", "good-first-issue", "beginner");

    private final RestClient http;

    public GithubRestAdapter(AppProperties props, RestClient.Builder builder) {
        String baseUrl = props.github().baseUrl();
        String apiHost = URI.create(baseUrl).getHost();
        String token = props.github().token();
        RestClient.Builder b = builder.clone()
                .baseUrl(baseUrl)
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .defaultHeader("User-Agent", "sujog-opportunity-hub");
        if (token != null && !token.isBlank()) {
            b.requestInterceptor((request, body, execution) -> {
                if (apiHost != null && apiHost.equalsIgnoreCase(request.getURI().getHost())) {
                    request.getHeaders().setBearerAuth(token);
                }
                return execution.execute(request, body);
            });
        }
        this.http = b.build();
    }

    @Override
    public List<GithubIssue> beginnerIssuesForRepo(String repoFullName, int limit) {
        Matcher m = REPO.matcher(repoFullName == null ? "" : repoFullName.trim());
        if (!m.matches()) {
            throw ApiException.badRequest("Use the owner/name form, for example spring-projects/spring-boot");
        }
        String owner = m.group(1);
        String name = m.group(2);
        try {
            JsonNode repo = http.get().uri("/repos/{owner}/{name}", owner, name).retrieve().body(JsonNode.class);
            String language = text(repo, "language");

            List<GithubIssue> found = new ArrayList<>();
            for (String label : BEGINNER_LABELS) {
                if (found.size() >= limit) {
                    break;
                }
                JsonNode issues = http.get()
                        .uri("/repos/{owner}/{name}/issues?labels={label}&state=open&per_page={n}",
                                owner, name, label, limit)
                        .retrieve().body(JsonNode.class);
                if (issues == null) {
                    continue;
                }
                for (JsonNode issue : issues) {
                    if (issue.has("pull_request")) {
                        continue;
                    }
                    GithubIssue mapped = map(issue, owner + "/" + name, language);
                    if (found.stream().noneMatch(f -> f.id() == mapped.id())) {
                        found.add(mapped);
                    }
                    if (found.size() >= limit) {
                        break;
                    }
                }
            }
            return found;
        } catch (RestClientResponseException e) {
            throw translate(e);
        } catch (RestClientException e) {
            throw new GithubUnavailableException(HttpStatus.BAD_GATEWAY, "GitHub could not be reached right now");
        }
    }

    @Override
    public List<GithubIssue> beginnerIssuesByLanguage(String language, int limit) {
        if (language == null || !LANGUAGE.matcher(language.trim()).matches()) {
            throw ApiException.badRequest("Enter a programming language such as java or python");
        }
        String query = "label:\"good first issue\" state:open is:issue language:" + language.trim();
        try {
            JsonNode result = http.get()
                    .uri("/search/issues?q={q}&sort=created&order=desc&per_page={n}", query, limit)
                    .retrieve().body(JsonNode.class);
            List<GithubIssue> found = new ArrayList<>();
            if (result != null && result.has("items")) {
                for (JsonNode issue : result.get("items")) {
                    String repoUrl = text(issue, "repository_url");
                    String repo = repoUrl == null ? "unknown"
                            : repoUrl.substring(repoUrl.indexOf("/repos/") + "/repos/".length());
                    found.add(map(issue, repo, language.trim()));
                }
            }
            return found;
        } catch (RestClientResponseException e) {
            throw translate(e);
        } catch (RestClientException e) {
            throw new GithubUnavailableException(HttpStatus.BAD_GATEWAY, "GitHub could not be reached right now");
        }
    }

    private GithubIssue map(JsonNode issue, String repo, String language) {
        List<String> labels = new ArrayList<>();
        if (issue.has("labels")) {
            issue.get("labels").forEach(l -> {
                String n = text(l, "name");
                if (n != null) {
                    labels.add(n);
                }
            });
        }
        return new GithubIssue(
                issue.path("id").asLong(),
                issue.path("number").asInt(),
                repo,
                text(issue, "title"),
                text(issue, "body"),
                text(issue, "html_url"),
                labels,
                language);
    }

    private static String text(JsonNode node, String field) {
        if (node == null || !node.hasNonNull(field)) {
            return null;
        }
        return node.get(field).asText();
    }

    private static GithubUnavailableException translate(RestClientResponseException e) {
        int code = e.getStatusCode().value();
        if (code == 404) {
            return new GithubUnavailableException(HttpStatus.NOT_FOUND, "That repository was not found on GitHub");
        }
        if (code == 403 || code == 429) {
            return new GithubUnavailableException(HttpStatus.TOO_MANY_REQUESTS,
                    "GitHub is limiting requests right now. Try again in a few minutes.");
        }
        return new GithubUnavailableException(HttpStatus.BAD_GATEWAY, "GitHub returned an unexpected response");
    }
}
