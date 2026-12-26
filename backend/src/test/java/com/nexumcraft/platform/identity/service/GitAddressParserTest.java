package com.nexumcraft.platform.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.identity.domain.GitCredentialType;
import org.junit.jupiter.api.Test;

class GitAddressParserTest {
    @Test
    void normalizesScpAndHttpsRepositoryAddresses() {
        GitRepositoryAddress ssh = GitAddressParser.parse(
                "git@Git.Example.com:team-a/app.git", GitCredentialType.SSH);
        GitRepositoryAddress https = GitAddressParser.parse(
                "https://Git.Example.com/team-a/app.git", GitCredentialType.HTTPS);

        assertThat(ssh.canonical()).isEqualTo("ssh://git.example.com/team-a/app");
        assertThat(https.canonical()).isEqualTo("https://git.example.com/team-a/app");
        assertThat(ssh.matches(GitAddressParser.parse(
                "ssh://git.example.com/team-a/app.git", GitCredentialType.SSH))).isTrue();
    }

    @Test
    void normalizesHttpsHostWithoutPathToRootPrefix() {
        GitRepositoryAddress https = GitAddressParser.parse(
                "https://Git.Example.com", GitCredentialType.HTTPS);

        assertThat(https.canonical()).isEqualTo("https://git.example.com/");
        assertThat(https.matches(GitAddressParser.parse(
                "https://git.example.com/team-a/app.git", GitCredentialType.HTTPS))).isTrue();
    }

    @Test
    void rejectsCredentialEmbeddedUrlsAndMismatchedProtocols() {
        assertThatThrownBy(() -> GitAddressParser.parse(
                "https://user:token@git.example.com/team-a/app.git", GitCredentialType.HTTPS))
                .isInstanceOf(GitCredentialException.class);
        assertThatThrownBy(() -> GitAddressParser.parse(
                "https://git.example.com/team-a/app.git", GitCredentialType.SSH))
                .isInstanceOf(GitCredentialException.class);
    }
}
