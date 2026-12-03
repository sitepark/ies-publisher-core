package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import java.util.List;
import org.junit.jupiter.api.Test;

class GetRedirectSitesTest {

  @Test
  void testOnlyManageableSites() {
    AccessControl accessControl = mock();
    when(accessControl.isAllowManageRedirects("1")).thenReturn(true);
    when(accessControl.isAllowManageRedirects("2")).thenReturn(false);
    SiteRepository siteRepository = mock();
    when(siteRepository.findAll()).thenReturn(List.of("1", "2"));

    assertThat(new GetRedirectSites(accessControl, siteRepository).get())
        .as("sites the user may manage")
        .containsExactly("1");
  }

  @Test
  void testNoSites() {
    AccessControl accessControl = mock();
    SiteRepository siteRepository = mock();
    when(siteRepository.findAll()).thenReturn(List.of());

    assertThat(new GetRedirectSites(accessControl, siteRepository).get()).as("no sites").isEmpty();
  }
}
