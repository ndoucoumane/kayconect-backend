package com.kayconnect.cards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.domain.DigitalCard;
import com.kayconnect.cards.domain.PublicIds;
import com.kayconnect.common.exception.BusinessRuleException;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class DigitalCardTests {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    @Test
    void followsTheNominalLifecycle() {
        DigitalCard card = newCard();
        assertThat(card.getStatus()).isEqualTo(CardStatus.DRAFT);
        assertThat(card.isPubliclyVisible()).isFalse();

        card.publish(NOW);
        assertThat(card.getStatus()).isEqualTo(CardStatus.ACTIVE);
        assertThat(card.getPublishedAt()).isEqualTo(NOW);
        assertThat(card.isPubliclyVisible()).isTrue();

        card.suspend(NOW);
        assertThat(card.isPubliclyVisible()).isFalse();
        assertThat(card.getSuspendedAt()).isEqualTo(NOW);

        card.reactivate();
        assertThat(card.getStatus()).isEqualTo(CardStatus.ACTIVE);
        assertThat(card.getSuspendedAt()).isNull();
    }

    @Test
    void archivingIsTerminalAndReleasesAliasAndPrimary() {
        DigitalCard card = newCard();
        card.changeAlias("awa-diop");
        card.markPrimary(true);
        card.publish(NOW);

        card.archive(NOW);

        assertThat(card.getStatus()).isEqualTo(CardStatus.ARCHIVED);
        assertThat(card.getAlias()).isNull();
        assertThat(card.isPrimary()).isFalse();
        assertThat(card.isPubliclyVisible()).isFalse();
        for (Consumer<DigitalCard> action : java.util.List.<Consumer<DigitalCard>>of(
                c -> c.publish(NOW), c -> c.suspend(NOW), DigitalCard::reactivate, c -> c.archive(NOW))) {
            assertThatThrownBy(() -> action.accept(card))
                    .isInstanceOf(BusinessRuleException.class)
                    .extracting("code").isEqualTo("INVALID_CARD_TRANSITION");
        }
        assertThatThrownBy(() -> card.markPrimary(true)).extracting("code").isEqualTo("CARD_ARCHIVED");
        assertThatThrownBy(card::requireNotArchived).extracting("code").isEqualTo("CARD_ARCHIVED");
    }

    @Test
    void rejectsTransitionsFromTheWrongState() {
        DigitalCard draft = newCard();
        assertThatThrownBy(() -> draft.suspend(NOW)).extracting("code").isEqualTo("INVALID_CARD_TRANSITION");
        assertThatThrownBy(draft::reactivate).extracting("code").isEqualTo("INVALID_CARD_TRANSITION");

        DigitalCard active = newCard();
        active.publish(NOW);
        assertThatThrownBy(() -> active.publish(NOW)).extracting("code").isEqualTo("INVALID_CARD_TRANSITION");
        assertThatThrownBy(active::reactivate).extracting("code").isEqualTo("INVALID_CARD_TRANSITION");

        DigitalCard draftToArchive = newCard();
        draftToArchive.archive(NOW);
        assertThat(draftToArchive.getStatus()).isEqualTo(CardStatus.ARCHIVED);
    }

    @Test
    void duplicateIsADraftWithItsOwnPublicId() {
        DigitalCard card = newCard();
        card.changeAlias("awa");
        card.markPrimary(true);
        card.publish(NOW);

        DigitalCard copy = card.duplicate("NEWPUBLICID1", "Copie");

        assertThat(copy.getStatus()).isEqualTo(CardStatus.DRAFT);
        assertThat(copy.getPublicId()).isEqualTo("NEWPUBLICID1");
        assertThat(copy.getAlias()).isNull();
        assertThat(copy.isPrimary()).isFalse();
        assertThat(copy.getHeadline()).isEqualTo(card.getHeadline());
        assertThat(copy.getProfileId()).isEqualTo(card.getProfileId());
    }

    @Test
    void publicIdsAreWellFormedAndDoNotCollide() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            ids.add(PublicIds.generate());
        }
        assertThat(ids).hasSize(10_000).allMatch(PublicIds::isWellFormed);
        assertThat(PublicIds.isWellFormed("abc")).isFalse();
        assertThat(PublicIds.isWellFormed("abcdefghijk!")).isFalse();
        assertThat(PublicIds.isWellFormed(null)).isFalse();
    }

    private static DigitalCard newCard() {
        return new DigitalCard(UUID.randomUUID(), UUID.randomUUID(), PublicIds.generate(), " Carte salon ", "Accroche");
    }
}
