package com.ndzela.admin.country.application;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class CountryBrandTest {

    @Test
    void malisBrandIsSkyersNotTheOldAngataPlaceholder() {
        assertEquals("SKYERS", CountryBrand.ofCountry("ML").company());
    }

    @Test
    void bothMaliTemplatesResolveToTheSkyersBrand() {
        CountryBrand skyers = CountryBrand.ofCountry("ML");
        assertSame(skyers, CountryBrand.ofTemplate("ML-CAR-1"));
        assertSame(skyers, CountryBrand.ofTemplate("ML-MOTO-1"));
    }

    @Test
    void theRetiredAngataTemplateResolvesToNothing() {
        assertNull(CountryBrand.ofTemplate("ML-1"));
    }
}
