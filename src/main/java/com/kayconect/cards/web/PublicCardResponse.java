package com.kayconect.cards.web;

import com.kayconect.cards.application.PublicCardView;

public record PublicCardResponse(String publicId, String permanentUrl, String alias, String aliasUrl) {

    static PublicCardResponse from(PublicCardView view) {
        return new PublicCardResponse(view.publicId(), view.permanentUrl(), view.alias(), view.aliasUrl());
    }
}
