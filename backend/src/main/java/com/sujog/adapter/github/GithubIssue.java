package com.sujog.adapter.github;

import java.util.List;

public record GithubIssue(long id, int number, String repo, String title, String body,
                          String url, List<String> labels, String language) {
}
