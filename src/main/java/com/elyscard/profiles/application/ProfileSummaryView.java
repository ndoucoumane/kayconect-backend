package com.elyscard.profiles.application;

import com.elyscard.profiles.domain.ProfessionalProfile;

public record ProfileSummaryView(ProfessionalProfile profile, String photoUrl) {
}
