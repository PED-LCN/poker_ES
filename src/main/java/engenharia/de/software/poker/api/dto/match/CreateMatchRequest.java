package engenharia.de.software.poker.api.dto.match;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateMatchRequest(
        @NotNull Long userId,
        @NotNull @Min(2) @Max(9) Integer minPlayersToStart,
        @NotNull @Min(2) @Max(9) Integer maxPlayers
) { }
