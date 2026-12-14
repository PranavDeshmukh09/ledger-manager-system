package com.ledgerflow.ledger;

import com.ledgerflow.common.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyUtilsTest {

    @Test
    void usesScaleFourWithHalfEvenRounding() {
        BigDecimal normalized = MoneyUtils.normalizePositiveAmount(new BigDecimal("10.12345"));
        assertThat(normalized).isEqualByComparingTo("10.1234");
        assertThat(normalized.scale()).isEqualTo(4);
    }

    @Test
    void rejectsZeroAndNegativeAmounts() {
        assertThatThrownBy(() -> MoneyUtils.normalizePositiveAmount(BigDecimal.ZERO))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> MoneyUtils.normalizePositiveAmount(new BigDecimal("-1.00")))
                .isInstanceOf(DomainException.class);
    }
}
