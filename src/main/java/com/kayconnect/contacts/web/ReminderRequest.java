package com.kayconnect.contacts.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record ReminderRequest(@NotBlank @Size(max = 200) String title, @NotNull Instant dueAt) {
}
