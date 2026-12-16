package com.kayconect.design.application;

import com.kayconect.design.domain.TemplateTier;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ConfiguredTemplateAccessPolicy implements TemplateAccessPolicy {

    private final DesignProperties properties;

    ConfiguredTemplateAccessPolicy(DesignProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean canUse(UUID userId, TemplateTier tier) {
        return tier == TemplateTier.FREE || properties.premiumOpen();
    }
}
