package com.kcserver.unit;

import com.kcserver.core.util.IbanFormat;
import com.kcserver.core.entity.Person;
import com.kcserver.core.entity.Verein;
import com.kcserver.core.validation.IbanValidator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IbanFormatTest {
    @Test void gruppiertUndNormalisiertOhneZeichenZuVerlieren() {
        assertNull(IbanFormat.format(null));
        assertEquals("", IbanFormat.format("  "));
        String expected = "DE89 3704 0044 0532 0130 00";
        assertEquals(expected, IbanFormat.format(" de89\t3704\u00a00044 0532013000\n"));
        assertEquals(expected, IbanFormat.format(expected));
        assertTrue(new IbanValidator().isValid(expected, null));
        assertEquals(42, IbanFormat.format("A".repeat(34)).length());
        var person = new Person(); person.setIban("DE89370400440532013000");
        var verein = new Verein(); verein.setIban("DE89370400440532013000");
        assertEquals(expected, person.getIban());
        assertEquals(expected, verein.getIban());
    }
}
