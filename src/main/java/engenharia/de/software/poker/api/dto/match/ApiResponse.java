package engenharia.de.software.poker.api.dto.match;

@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
public record ApiResponse(boolean success, String message, Long roundId) {
    public ApiResponse(boolean success, String message) {
        this(success, message, null);
    }
}
