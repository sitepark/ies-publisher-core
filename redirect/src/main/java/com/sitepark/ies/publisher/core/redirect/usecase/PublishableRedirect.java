package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import org.jspecify.annotations.Nullable;

/**
 * A redirect as it is written to the rule file of a site.
 *
 * @param source the normalized source
 * @param matchType whether the source must equal or only start the request path
 * @param status how requests are answered
 * @param target the article or URL to redirect to
 * @param groupName the name of the rule's group, or {@code null}
 */
public record PublishableRedirect(
    String source,
    RedirectMatchType matchType,
    RedirectStatus status,
    RedirectTarget target,
    @Nullable String groupName) {}
