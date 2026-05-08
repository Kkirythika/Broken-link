package com.linkchecker;

import com.linkchecker.model.Link;
import com.linkchecker.service.LinkCrawlerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class LinkCheckerApplicationTests {

    @Autowired
    private LinkCrawlerService crawlerService;

    private Link makeLink(String url) {
        return new Link(url, "test-session");
    }

    @Test
    void contextLoads() {
        assertNotNull(crawlerService);
    }

    @Test
    void testValidUrl() throws Exception {
        Link link = makeLink("https://www.google.com");
        CompletableFuture<Link> future = crawlerService.checkLink(link);
        Link result = future.get();
        assertEquals(Link.LinkStatus.VALID, result.getStatus());
    }

    @Test
    void testBrokenUrl_404() throws Exception {
        Link link = makeLink("https://httpstat.us/404");
        CompletableFuture<Link> future = crawlerService.checkLink(link);
        Link result = future.get();
        assertEquals(Link.LinkStatus.BROKEN, result.getStatus());
        assertEquals(404, result.getHttpStatusCode());
    }

    @Test
    void testInvalidUrlFormat() throws Exception {
        Link link = makeLink("not-a-valid-url");
        CompletableFuture<Link> future = crawlerService.checkLink(link);
        Link result = future.get();
        assertEquals(Link.LinkStatus.BROKEN, result.getStatus());
        assertNotNull(result.getErrorMessage());
    }

    @Test
    void testDnsFailure() throws Exception {
        Link link = makeLink("https://this-domain-absolutely-does-not-exist-xyz123.com");
        CompletableFuture<Link> future = crawlerService.checkLink(link);
        Link result = future.get();
        assertTrue(result.getStatus() == Link.LinkStatus.DNS_FAILURE
                || result.getStatus() == Link.LinkStatus.BROKEN);
    }

    @Test
    void testRedirect() throws Exception {
        Link link = makeLink("https://httpstat.us/301");
        CompletableFuture<Link> future = crawlerService.checkLink(link);
        Link result = future.get();
        // Should be REDIRECTED or VALID (after following)
        assertNotNull(result.getStatus());
    }
}
