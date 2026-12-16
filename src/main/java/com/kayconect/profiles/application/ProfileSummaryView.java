package com.kayconect.profiles.application;

import com.kayconect.profiles.domain.ProfessionalProfile;

public record ProfileSummaryView(ProfessionalProfile profile, String photoUrl) {
}
