package com.kayconnect.profiles.application;

import com.kayconnect.profiles.domain.ProfessionalProfile;

public record ProfileSummaryView(ProfessionalProfile profile, String photoUrl) {
}
