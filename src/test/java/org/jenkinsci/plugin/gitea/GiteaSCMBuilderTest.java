package org.jenkinsci.plugin.gitea;

import jenkins.plugins.git.GitTagSCMHead;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;

@WithJenkins
class GiteaSCMBuilderTest {

    private static final String SERVER_URL = "https://gitea.test";

    private final GiteaSCMSource source = new GiteaSCMSource(SERVER_URL, "ORG", "my-lib");

    @Test
    void given__gitea_tag_head__when__building__then__tag_ref_is_fetched(JenkinsRule j) {
        GiteaSCMBuilder builder = new GiteaSCMBuilder(source, new TagSCMHead("v1", 0L), null);
        assertThat(builder.refSpecs(), contains("+refs/tags/v1:refs/tags/@{remote}/v1"));
    }

    /**
     * {@code @Library('my-lib@v1')} resolves the tag through
     * {@link jenkins.plugins.git.AbstractGitSCMSource#retrieve(String, hudson.model.TaskListener, hudson.model.Item)},
     * which returns a plain {@link GitTagSCMHead}, not the Gitea {@link TagSCMHead} subclass.
     */
    @Test
    void given__git_tag_head__when__building__then__tag_ref_is_fetched(JenkinsRule j) {
        GiteaSCMBuilder builder = new GiteaSCMBuilder(source, new GitTagSCMHead("v1", 0L), null);
        assertThat(builder.refSpecs(), contains("+refs/tags/v1:refs/tags/@{remote}/v1"));
    }

    @Test
    void given__branch_head__when__building__then__branch_ref_is_fetched(JenkinsRule j) {
        GiteaSCMBuilder builder = new GiteaSCMBuilder(source, new BranchSCMHead("main"), null);
        assertThat(builder.refSpecs(), contains("+refs/heads/main:refs/remotes/@{remote}/main"));
    }
}
