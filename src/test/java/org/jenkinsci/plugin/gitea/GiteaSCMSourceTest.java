package org.jenkinsci.plugin.gitea;

import hudson.model.TaskListener;
import java.io.IOException;
import java.util.EnumSet;
import java.util.List;
import jenkins.scm.api.SCMHeadOrigin;
import jenkins.scm.api.mixin.ChangeRequestCheckoutStrategy;
import org.jenkinsci.plugin.gitea.client.api.GiteaOrganization;
import org.jenkinsci.plugin.gitea.client.api.GiteaRepository;
import org.jenkinsci.plugin.gitea.client.api.GiteaUser;
import org.jenkinsci.plugin.gitea.client.api.GiteaVersion;
import org.jenkinsci.plugin.gitea.client.mock.MockGiteaConnection;
import org.jenkinsci.plugin.gitea.client.mock.MockGiteaConnectionFactory;
import org.jenkinsci.plugin.gitea.servers.GiteaServer;
import org.jenkinsci.plugin.gitea.servers.GiteaServers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

@WithJenkins
class GiteaSCMSourceTest {

    private static final String SERVER_URL = "http://gitea.test/source";

    private GiteaSCMSource source;
    private BranchSCMHead targetHead;
    private BranchSCMRevision targetRevision;

    @BeforeEach
    void setUp(JenkinsRule j) throws IOException {
        MockGiteaConnectionFactory.reset();
        GiteaServers.get().addServer(new GiteaServer("test", SERVER_URL, false, null));
        source = new GiteaSCMSource(SERVER_URL, "acme", "app");
        source.setCredentialsId("gitea");
        source.setTraits(List.of(new ForkPullRequestDiscoveryTrait(
                EnumSet.of(ChangeRequestCheckoutStrategy.MERGE),
                new ForkPullRequestDiscoveryTrait.TrustContributors())));
        targetHead = new BranchSCMHead("main");
        targetRevision = new BranchSCMRevision(targetHead, "1111111111111111111111111111111111111111");
    }

    @Test
    void getTrustedRevisionFetchesRepositoryWhenNullOnModernGitea() throws Exception {
        MockGiteaConnectionFactory.register(
                mockConnection("1.22.0", null, List.of(new GiteaUser("alice", "Alice", "", ""))),
                SERVER_URL);

        PullRequestSCMRevision trustedPr = forkPullRequestRevision("alice");
        PullRequestSCMRevision untrustedPr = forkPullRequestRevision("bob");

        assertThat(source.getTrustedRevision(trustedPr, TaskListener.NULL), is(trustedPr));
        assertThat(source.getTrustedRevision(untrustedPr, TaskListener.NULL), is(targetRevision));
    }

    @Test
    void getTrustedRevisionHandlesNullPermissionsOnOlderGitea() throws Exception {
        MockGiteaConnectionFactory.register(
                mockConnection("1.11.0", null, List.of(new GiteaUser("alice", "Alice", "", ""))),
                SERVER_URL);

        PullRequestSCMRevision prRevision = forkPullRequestRevision("alice");

        assertThat(source.getTrustedRevision(prRevision, TaskListener.NULL), is(targetRevision));
    }

    @Test
    void getTrustedRevisionUsesAdminPermissionsOnOlderGitea() throws Exception {
        GiteaRepository.Permissions adminPermissions = new GiteaRepository.Permissions();
        adminPermissions.setAdmin(true);
        MockGiteaConnectionFactory.register(
                mockConnection("1.11.0", adminPermissions, List.of(new GiteaUser("alice", "Alice", "", ""))),
                SERVER_URL);

        PullRequestSCMRevision prRevision = forkPullRequestRevision("alice");

        assertThat(source.getTrustedRevision(prRevision, TaskListener.NULL), is(prRevision));
    }

    private PullRequestSCMRevision forkPullRequestRevision(String originOwner) {
        PullRequestSCMHead head = new PullRequestSCMHead(
                "PR-1",
                1L,
                targetHead,
                ChangeRequestCheckoutStrategy.MERGE,
                new SCMHeadOrigin.Fork(originOwner),
                originOwner,
                "app",
                "feature");
        return new PullRequestSCMRevision(
                head,
                targetRevision,
                new BranchSCMRevision(new BranchSCMHead("feature"), "2222222222222222222222222222222222222222"));
    }

    private static MockGiteaConnection mockConnection(
            String version, GiteaRepository.Permissions permissions, List<GiteaUser> collaborators) {
        GiteaOrganization acme = new GiteaOrganization("acme", "Acme", "", "", "", "");
        GiteaRepository repo = new GiteaRepository();
        repo.setOwner(acme);
        repo.setName("app");
        repo.setFullName("acme/app");
        repo.setHtmlUrl(SERVER_URL + "/acme/app");
        repo.setPermissions(permissions);

        MockGiteaConnection connection = new MockGiteaConnection("bob") {
            @Override
            public GiteaVersion fetchVersion() {
                GiteaVersion v = new GiteaVersion();
                v.setVersion(version);
                return v;
            }

            @Override
            public List<GiteaUser> fetchCollaborators(String username, String name) {
                return collaborators;
            }
        };
        connection.withOrg(acme);
        connection.withRepo(repo);
        return connection;
    }
}
