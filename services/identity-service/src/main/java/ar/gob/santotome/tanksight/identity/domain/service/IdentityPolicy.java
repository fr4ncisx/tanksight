package ar.gob.santotome.tanksight.identity.domain.service;

import ar.gob.santotome.tanksight.identity.domain.exception.IdentityDomainException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

public final class IdentityPolicy {

  private static final int MIN_PASSWORD_LENGTH = 10;
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  public String normalizeEmail(String rawEmail) {
    if (rawEmail == null || rawEmail.isBlank()) {
      throw new IdentityDomainException("EMAIL_REQUIRED", 400, "Email is required");
    }
    String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
    int at = normalized.indexOf('@');
    int dot = normalized.lastIndexOf('.');
    if (at <= 0 || dot <= at + 1 || dot >= normalized.length() - 1 || normalized.contains(" ")) {
      throw new IdentityDomainException("EMAIL_INVALID", 400, "Email format is invalid");
    }
    return normalized;
  }

  public String normalizeDni(String rawDni) {
    if (rawDni == null) {
      throw new IdentityDomainException("DNI_INVALID", 400, "DNI is required");
    }
    String digits = rawDni.replaceAll("[^0-9]", "");
    if (digits.length() < 7 || digits.length() > 8) {
      throw new IdentityDomainException("DNI_INVALID", 400, "DNI must have 7 or 8 digits");
    }
    return digits;
  }

  public String normalizeCustomerNumber(String rawCustomerNumber) {
    if (rawCustomerNumber == null || rawCustomerNumber.isBlank()) {
      throw new IdentityDomainException(
          "CUSTOMER_NUMBER_REQUIRED", 400, "Customer number is required");
    }
    String digits = rawCustomerNumber.trim().replaceAll("\\s+", "");
    if (!digits.matches("^[0-9]{4,32}$")) {
      throw new IdentityDomainException(
          "CUSTOMER_NUMBER_INVALID", 400, "Customer number must contain only digits");
    }
    return digits;
  }

  public String normalizePhone(String rawPhone) {
    if (rawPhone == null || rawPhone.isBlank()) {
      throw new IdentityDomainException("PHONE_INVALID", 400, "Phone number is required");
    }
    String cleaned = rawPhone.trim();
    boolean leadingPlus = cleaned.startsWith("+");
    String digits = cleaned.replaceAll("[^0-9]", "");
    if (digits.length() < 8 || digits.length() > 15) {
      throw new IdentityDomainException(
          "PHONE_INVALID", 400, "Phone number must have between 8 and 15 digits");
    }
    return leadingPlus ? "+" + digits : digits;
  }

  public String normalizeRequiredText(String raw, String errorCode, String label, int min, int max) {
    if (raw == null) {
      throw new IdentityDomainException(errorCode, 400, label + " is required");
    }
    String trimmed = raw.trim().replaceAll("\\s+", " ");
    if (trimmed.length() < min || trimmed.length() > max) {
      throw new IdentityDomainException(
          errorCode, 400, label + " must be between " + min + " and " + max + " characters");
    }
    return trimmed;
  }

  public String normalizeOptionalText(String raw, int max) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    String trimmed = raw.trim().replaceAll("\\s+", " ");
    if (trimmed.length() > max) {
      throw new IdentityDomainException(
          "INVALID_REQUEST", 400, "Field exceeds maximum length of " + max + " characters");
    }
    return trimmed;
  }

  public String[] splitFullName(String fullName) {
    String cleaned = fullName == null ? "" : fullName.trim().replaceAll("\\s+", " ");
    int space = cleaned.indexOf(' ');
    if (space <= 0) {
      return new String[] {cleaned, cleaned};
    }
    return new String[] {cleaned.substring(0, space), cleaned.substring(space + 1)};
  }

  public String[] splitStreetAddress(String rawAddress) {
    String cleaned = rawAddress == null ? "" : rawAddress.trim().replaceAll("\\s+", " ");
    int comma = cleaned.indexOf(',');
    String streetLine = comma >= 0 ? cleaned.substring(0, comma).trim() : cleaned;
    int lastSpace = streetLine.lastIndexOf(' ');
    if (lastSpace <= 0) {
      return new String[] {streetLine, ""};
    }
    String tail = streetLine.substring(lastSpace + 1);
    if (tail.chars().anyMatch(Character::isDigit)) {
      return new String[] {streetLine.substring(0, lastSpace).trim(), tail};
    }
    return new String[] {streetLine, ""};
  }

  public String maskNamePart(String value) {
    String cleaned = value == null ? "" : value.trim();
    if (cleaned.isEmpty()) {
      return "****";
    }
    return cleaned.substring(0, 1) + "****";
  }

  public String maskDni(String dni) {
    String digits = dni == null ? "" : dni.replaceAll("[^0-9]", "");
    if (digits.length() >= 8) {
      return digits.substring(0, 2) + "***" + digits.substring(digits.length() - 3);
    }
    if (digits.length() >= 5) {
      return digits.substring(0, 1) + "***" + digits.substring(digits.length() - 3);
    }
    return "****";
  }

  public String maskStreetName(String streetName) {
    String cleaned = streetName == null ? "" : streetName.trim().replaceAll("\\s+", " ");
    if (cleaned.isEmpty()) {
      return "****";
    }
    String[] parts = cleaned.split(" ");
    if (parts.length == 2 && parts[0].equalsIgnoreCase("Av.")) {
      return parts[0] + " " + maskLeadingTwo(parts[1]);
    }
    if (parts.length > 2 && parts[0].equalsIgnoreCase("Av.")) {
      return parts[0] + " ****";
    }
    return maskLeadingTwo(cleaned);
  }

  public String maskStreetNumber(String number) {
    String cleaned = number == null ? "" : number.trim();
    if (cleaned.isEmpty()) {
      return "**";
    }
    if (cleaned.length() >= 4) {
      return cleaned.substring(0, 2) + "**";
    }
    return cleaned.substring(0, 1) + "*";
  }

  private static String maskLeadingTwo(String input) {
    return input.length() <= 2 ? input.substring(0, 1) + "****" : input.substring(0, 2) + "****";
  }

  public boolean namesMatch(String expected, String provided) {
    return canonicalName(expected).equals(canonicalName(provided));
  }

  public void validatePassword(String rawPassword) {
    if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
      throw new IdentityDomainException(
          "PASSWORD_TOO_SHORT", 400, "Password must be at least 10 characters long");
    }
    boolean hasUpper = false;
    boolean hasLower = false;
    boolean hasDigit = false;
    boolean hasSymbol = false;
    for (int i = 0; i < rawPassword.length(); i++) {
      char ch = rawPassword.charAt(i);
      if (Character.isUpperCase(ch)) {
        hasUpper = true;
      } else if (Character.isLowerCase(ch)) {
        hasLower = true;
      } else if (Character.isDigit(ch)) {
        hasDigit = true;
      } else if (!Character.isWhitespace(ch)) {
        hasSymbol = true;
      }
    }
    if (!hasUpper || !hasLower || !hasDigit || !hasSymbol) {
      throw new IdentityDomainException(
          "PASSWORD_WEAK",
          400,
          "Password must include uppercase, lowercase, number, and symbol");
    }
  }

  public String generateOpaqueToken() {
    byte[] bytes = new byte[32];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  public String generateProvisionalCustomerNumber() {
    return "9" + String.format("%07d", SECURE_RANDOM.nextInt(10_000_000));
  }

  public String sha256Hex(String raw) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 unavailable", ex);
    }
  }

  private static String canonicalName(String input) {
    if (input == null) {
      return "";
    }
    String normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD);
    return normalized
        .replaceAll("\\p{M}+", "")
        .replaceAll("\\s+", " ")
        .toLowerCase(Locale.ROOT);
  }
}
