package com.elyscard.profiles.web;

import com.elyscard.profiles.domain.Visibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DocumentMetadataRequest(@NotBlank @Size(max = 150) String title, Visibility visibility) {
}
