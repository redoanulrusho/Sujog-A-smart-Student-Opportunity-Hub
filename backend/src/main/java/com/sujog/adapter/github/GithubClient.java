package com.sujog.adapter.github;

import java.util.List;

public interface GithubClient {

    List<GithubIssue> beginnerIssuesForRepo(String repoFullName, int limit);

    List<GithubIssue> beginnerIssuesByLanguage(String language, int limit);
}
