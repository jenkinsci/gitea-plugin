package org.jenkinsci.plugin.gitea;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import jenkins.scm.api.SCMHead;
import jenkins.scm.api.SCMHeadOrigin;
import jenkins.scm.api.SCMRevision;
import jenkins.scm.api.mixin.ChangeRequestCheckoutStrategy;
import org.jenkinsci.plugin.gitea.client.api.GiteaIssueState;
import org.jenkinsci.plugin.gitea.client.api.GiteaOwner;
import org.jenkinsci.plugin.gitea.client.api.GiteaPullRequest;
import org.jenkinsci.plugin.gitea.client.api.GiteaPullRequestEvent;
import org.jenkinsci.plugin.gitea.client.api.GiteaPullRequestEventType;
import org.jenkinsci.plugin.gitea.client.api.GiteaRepository;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;

@WithJenkins
class GiteaPullSCMEventTest {

    @Test
    void headsFor_recognizesRenamedForkRepositoryAsFork(JenkinsRule r) {
        GiteaSCMSource source = new GiteaSCMSource("https://gitea.example.com", "targetOwner", "targetRepo");
        source.setTraits(Collections.singletonList(
                new ForkPullRequestDiscoveryTrait(
                        EnumSet.of(ChangeRequestCheckoutStrategy.MERGE),
                        new ForkPullRequestDiscoveryTrait.TrustEveryone()
                )
        ));

        GiteaPullRequestEvent event = new GiteaPullRequestEvent();
        event.setAction(GiteaPullRequestEventType.OPENED);
        event.setNumber(42L);

        GiteaRepository baseRepo = new GiteaRepository();
        baseRepo.setName("targetRepo");
        GiteaOwner baseOwner = new GiteaOwner();
        baseOwner.setUsername("targetOwner");
        baseRepo.setOwner(baseOwner);
        event.setRepository(baseRepo);

        GiteaPullRequest pr = new GiteaPullRequest();
        pr.setNumber(42L);
        pr.setState(GiteaIssueState.OPEN);

        GiteaPullRequest.Reference base = new GiteaPullRequest.Reference();
        base.setRef("main");
        base.setSha("0000000000000000000000000000000000000000");
        base.setRepo(baseRepo);
        pr.setBase(base);

        GiteaRepository headRepo = new GiteaRepository();
        headRepo.setName("renamed-fork-repo");
        GiteaOwner headOwner = new GiteaOwner();
        headOwner.setUsername("forkOwner");
        headRepo.setOwner(headOwner);

        GiteaPullRequest.Reference head = new GiteaPullRequest.Reference();
        head.setRef("feature");
        head.setSha("1111111111111111111111111111111111111111");
        head.setRepo(headRepo);
        pr.setHead(head);

        event.setPullRequest(pr);

        GiteaPullSCMEvent scmEvent = new GiteaPullSCMEvent(event, "?");
        Map<SCMHead, SCMRevision> heads = scmEvent.headsFor(source);

        assertThat(heads.size(), is(1));
        SCMHead scmHead = heads.keySet().iterator().next();
        assertThat(scmHead.getOrigin(), is(instanceOf(SCMHeadOrigin.Fork.class)));
    }
}
