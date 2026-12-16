package com.kayconect.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.subscriptions.application.Amounts;
import com.kayconect.subscriptions.domain.BillingPeriod;
import com.kayconect.subscriptions.domain.BillingSubject;
import com.kayconect.subscriptions.domain.Subscription;
import com.kayconect.subscriptions.domain.SubscriptionStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SubscriptionDomainTests {

    private static final Duration GRACE = Duration.ofDays(7);
    private static final Instant START = Instant.parse("2026-01-31T10:00:00Z");

    @Test
    void periodsFollowCalendarMonths() {
        assertThat(BillingPeriod.MONTHLY.endFrom(START)).isEqualTo(Instant.parse("2026-02-28T10:00:00Z"));
        assertThat(BillingPeriod.YEARLY.endFrom(START)).isEqualTo(Instant.parse("2027-01-31T10:00:00Z"));
    }

    @Test
    void statusIsDeducedFromThePeriodAndTheGracePeriod() {
        Subscription subscription = subscription(START, Instant.parse("2026-03-01T00:00:00Z"), 3000);
        Instant end = subscription.getCurrentPeriodEnd();

        assertThat(subscription.statusAt(end.minusSeconds(1), GRACE)).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(subscription.statusAt(end, GRACE)).isEqualTo(SubscriptionStatus.PAST_DUE);
        assertThat(subscription.statusAt(end.plus(GRACE).minusSeconds(1), GRACE)).isEqualTo(SubscriptionStatus.PAST_DUE);
        assertThat(subscription.statusAt(end.plus(GRACE), GRACE)).isEqualTo(SubscriptionStatus.EXPIRED);
        assertThat(subscription.accessEnd(GRACE)).isEqualTo(end.plus(GRACE));

        subscription.cancelAtPeriodEnd(end.minusSeconds(1), GRACE);
        assertThat(subscription.statusAt(end, GRACE)).isEqualTo(SubscriptionStatus.EXPIRED);
        assertThat(subscription.accessEnd(GRACE)).isEqualTo(end);
        assertThatThrownBy(() -> subscription.resume(end, GRACE)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void creditIsTheUnusedShareOfThePeriodPriceRoundedDown() {
        Instant end = START.plus(Duration.ofDays(30));
        Subscription subscription = subscription(START, end, 3000);

        assertThat(subscription.remainingCredit(START)).isEqualTo(3000);
        assertThat(subscription.remainingCredit(START.plus(Duration.ofDays(10)))).isEqualTo(2000);
        assertThat(subscription.remainingCredit(START.plus(Duration.ofDays(29)).plusSeconds(1))).isEqualTo(99);
        assertThat(subscription.remainingCredit(end)).isZero();
    }

    @Test
    void renewalExtendsThePeriodAndReactivatesRenewal() {
        Instant end = START.plus(Duration.ofDays(30));
        Subscription subscription = subscription(START, end, 3000);
        subscription.cancelAtPeriodEnd(START, GRACE);

        subscription.extend(BillingPeriod.MONTHLY.endFrom(end), 3000, UUID.randomUUID());

        assertThat(subscription.getCurrentPeriodStart()).isEqualTo(START);
        assertThat(subscription.getCurrentPeriodEnd()).isEqualTo(BillingPeriod.MONTHLY.endFrom(end));
        assertThat(subscription.getPeriodPrice()).isEqualTo(6000);
        assertThat(subscription.isCancelAtPeriodEnd()).isFalse();
    }

    @Test
    void amountsUseASpaceAsThousandsSeparator() {
        assertThat(Amounts.format(2500)).isEqualTo("2 500");
        assertThat(Amounts.format(1250000)).isEqualTo("1 250 000");
        assertThat(Amounts.format(0)).isEqualTo("0");
    }

    private static Subscription subscription(Instant start, Instant end, long price) {
        Subscription subscription = new Subscription(BillingSubject.personal(UUID.randomUUID()));
        subscription.start(UUID.randomUUID(), BillingPeriod.MONTHLY, 1, null, start, end, price, UUID.randomUUID());
        return subscription;
    }
}
