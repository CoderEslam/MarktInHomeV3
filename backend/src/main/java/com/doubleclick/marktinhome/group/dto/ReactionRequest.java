package com.doubleclick.marktinhome.group.dto;

import com.doubleclick.marktinhome.group.ReactionType;
import jakarta.validation.constraints.NotNull;

public record ReactionRequest(@NotNull ReactionType reaction) {
}
