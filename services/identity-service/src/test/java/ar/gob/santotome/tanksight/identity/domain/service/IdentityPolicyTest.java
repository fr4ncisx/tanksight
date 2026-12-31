package ar.gob.santotome.tanksight.identity.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.gob.santotome.tanksight.identity.domain.exception.IdentityDomainException;
import org.junit.jupiter.api.Test;

class IdentityPolicyTest {

  private final IdentityPolicy policy = new IdentityPolicy();

  @Test
  void normalizesIdentifiersAndMatchesNamesIgnoringAccents() {
    assertThat(policy.normalizeEmail("  User@SantoTome.Gob.AR  "))
        .isEqualTo("user@santotome.gob.ar");
    assertThat(policy.normalizeDni("30.111.222")).isEqualTo("30111222");
    assertThat(policy.normalizeCustomerNumber(" 10000101 ")).isEqualTo("10000101");
    assertThatThrownBy(() -> policy.normalizeCustomerNumber("ST-000101"))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("CUSTOMER_NUMBER_INVALID");
    assertThat(policy.namesMatch("Lucía   Fernández", "lucia fernandez")).isTrue();
  }

  @Test
  void rejectsInvalidDniAndShortPasswords() {
    assertThatThrownBy(() -> policy.normalizeDni("12345"))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("DNI_INVALID");

    assertThatThrownBy(() -> policy.validatePassword("short"))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("PASSWORD_TOO_SHORT");

    assertThatThrownBy(() -> policy.validatePassword("aaaaaaaaaa"))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("PASSWORD_WEAK");

    assertThatThrownBy(() -> policy.validatePassword("NoSymbol1234"))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("PASSWORD_WEAK");

    assertThatThrownBy(() -> policy.normalizeEmail("not-an-email"))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("EMAIL_INVALID");

    policy.validatePassword("StrongPass2026!");
    assertThat(policy.normalizePhone("+54 9 342 512-3456")).isEqualTo("+5493425123456");
    assertThat(policy.normalizePhone("3425123456")).isEqualTo("3425123456");
    assertThatThrownBy(() -> policy.normalizePhone(null))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("PHONE_INVALID");
    assertThatThrownBy(() -> policy.normalizePhone("12345"))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("PHONE_INVALID");
    assertThat(policy.normalizeRequiredText("  Av. 7   de Marzo ", "INVALID_REQUEST", "Street", 2, 120))
        .isEqualTo("Av. 7 de Marzo");
    assertThatThrownBy(() -> policy.normalizeRequiredText(null, "INVALID_REQUEST", "Street", 2, 120))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.normalizeRequiredText("a", "INVALID_REQUEST", "Street", 2, 120))
        .isInstanceOf(IdentityDomainException.class);
    assertThat(policy.normalizeOptionalText(null, 40)).isNull();
    assertThat(policy.normalizeOptionalText("   ", 40)).isNull();
    assertThat(policy.normalizeOptionalText("  Piso 2 ", 40)).isEqualTo("Piso 2");
    assertThatThrownBy(() -> policy.normalizeOptionalText("abcdef", 3))
        .isInstanceOf(IdentityDomainException.class);
    assertThat(policy.splitFullName("Lucía Fernández")).containsExactly("Lucía", "Fernández");
    assertThat(policy.splitFullName("Unico")).containsExactly("Unico", "Unico");
    assertThat(policy.splitStreetAddress("Av. 7 de Marzo 1840, Santo Tomé"))
        .containsExactly("Av. 7 de Marzo", "1840");
    assertThat(policy.splitStreetAddress("Calle Sin Numero"))
        .containsExactly("Calle Sin Numero", "");
    assertThat(policy.maskNamePart("Lucía")).isEqualTo("L****");
    assertThat(policy.maskNamePart("")).isEqualTo("****");
    assertThat(policy.maskDni("32444555")).isEqualTo("32***555");
    assertThat(policy.maskDni("9876543")).isEqualTo("9***543");
    assertThat(policy.maskDni("12")).isEqualTo("****");
    assertThat(policy.maskStreetName("Iriondo")).isEqualTo("Ir****");
    assertThat(policy.maskStreetName("Av. Luján")).isEqualTo("Av. Lu****");
    assertThat(policy.maskStreetName("Av. 7 de Marzo")).isEqualTo("Av. ****");
    assertThat(policy.maskStreetNumber("2450")).isEqualTo("24**");
    assertThat(policy.maskStreetNumber("42")).isEqualTo("4*");
    assertThat(policy.maskStreetNumber("")).isEqualTo("**");
    assertThat(policy.generateProvisionalCustomerNumber()).matches("^9[0-9]{7}$");
  }
}
