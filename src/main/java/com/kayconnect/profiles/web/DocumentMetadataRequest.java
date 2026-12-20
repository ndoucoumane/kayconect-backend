package com.kayconnect.profiles.web;

import com.kayconnect.profiles.domain.Visibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DocumentMetadataRequest(@NotBlank @Size(max = 150) String title, Visibility visibility) {
}
