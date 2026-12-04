package com.ndzela.admin.driver;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// The printed contract: the signed facts, the audit, Malian branding and editing after signing
class ContractPdfTest extends AbstractContractTest {
    @Test
    void theContractPdfContainsTheSignedFactsAndIsAudited() throws Exception {
        String vehicle = newVehicle(manager);
        String driver = id(createDriver(manager, DriverJson.create(vehicle, center).personal("lastName", "ATALIB AG").personal("firstName", "Almousleck")).andExpect(status().isCreated()));
        String contractId = com.jayway.jsonpath.JsonPath.read(send(get("/api/v1/contracts?driverId=" + driver), manager).andReturn().getResponse().getContentAsString(), "$[0].id");

        byte[] pdf = send(get("/api/v1/contracts/" + contractId + "/pdf"), manager).andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        PdfReader reader = new PdfReader(pdf);
        StringBuilder text = new StringBuilder();
        PdfTextExtractor extractor = new PdfTextExtractor(reader);
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            text.append(extractor.getTextFromPage(page)).append('\n');
        }
        String all = text.toString().replaceAll("[\\s\\u00A0]", "");
        assertTrue(reader.getNumberOfPages() >= 6, "a full contract, not a summary: " + reader.getNumberOfPages() + " pages");
        java.nio.file.Files.write(java.nio.file.Path.of("target/contract-sample.pdf"), pdf);
        for (String expected : new String[]{"CONTRAT DE LOCATION DE VÉHICULE", "NDZ-00000001", "ATALIB AG", "ALMOUSLECK", "ARTICLE 18 : ANNEXES", "250 000 FCFA", "23 000 FCFA", "1 248 jours",
                "GA-LBV-01-02-2024-B12-00707", "Ndzela SARL", "ndzelagabon@gmail.com", "Non renseigné", "À compléter", "MENTION MANUSCRITE OBLIGATOIRE DU LOCATAIRE", "Du LUNDI au SAMEDI inclus"}) {
            assertTrue(all.contains(expected.replaceAll("[\\s\\u00A0]", "")), "missing in the PDF: " + expected);
        }
        assertTrue(!all.contains("NDZELA"), "the company is written Ndzela");
        assertEquals(1, auditRows("CONTRACT_PRINTED"));
    }

    @Test
    void aSignedContractKeepsItsDataWhenTheDriverIsEditedLater() throws Exception {
        DriverJson body = DriverJson.create(newVehicle(manager), center).personal("city", "Libreville");
        String driver = id(createDriver(manager, body).andExpect(status().isCreated()));
        String contractId = com.jayway.jsonpath.JsonPath.read(send(get("/api/v1/contracts?driverId=" + driver), manager).andReturn().getResponse().getContentAsString(), "$[0].id");

        send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/drivers/" + driver).contentType("application/json")
                .content(body.personal("city", "Port-Gentil").personal("address", "Nouvelle adresse").buildUpdate()), manager).andExpect(status().isOk());
        assertTrue(jdbc.queryForObject("select snapshot from contracts", String.class).contains("\"city\":\"Libreville\""));
        assertTrue(!jdbc.queryForObject("select snapshot from contracts", String.class).contains("Port-Gentil"));
        send(get("/api/v1/contracts/" + contractId + "/pdf"), manager).andExpect(status().isOk());
    }

    @Test
    void theMaliCarContractCarriesTheSkyersBrandAndItsOwnTerms() throws Exception {
        jdbc.update("update countries set contract_template = 'ML-CAR-1', legal_name = 'SKYERS' where code = 'ML'");
        String vehicle = id(postJson("/api/v1/vehicles", com.ndzela.admin.vehicle.VehicleApiTest.json("V-ML-CAR-1", "ML-CAR-1").replace("\"dailyRent\":23000", "\"dailyRent\":20000"),
                maliManager).andExpect(status().isCreated()));
        String driver = id(createDriver(maliManager, DriverJson.create(vehicle, newCenter(maliManager, "Centre Mali"))).andExpect(status().isCreated()));
        String contractId = com.jayway.jsonpath.JsonPath.read(send(get("/api/v1/contracts?driverId=" + driver), maliManager).andReturn().getResponse().getContentAsString(), "$[0].id");

        byte[] pdf = send(get("/api/v1/contracts/" + contractId + "/pdf"), maliManager).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertTrue(pdf.length > 0, "the PDF is not empty");
        java.nio.file.Files.write(java.nio.file.Path.of("target/mali-car-sample.pdf"), pdf);
        String all = textOf(pdf);
        assertTrue(all.contains("SKYERS"), "the company is Skyers");
        assertTrue(all.contains("20 000 FCFA"), "the daily rent");
        assertTrue(all.contains("14") && all.contains("2 500 FCFA"), "the 14h cap and its overage rate");
        assertTrue(all.contains("CECAM"), "the Malian arbitration chamber");
        assertTrue(all.contains("CONTRAT DE LOCATION DE VÉHICULE"), "a car contract is titled \"véhicule\", not \"moto\"");
        for (String left : new String[]{"NDZELA", "Libreville", "gabonais", "gabonaise", "au Gabon", "Caution", "caution"}) {
            assertTrue(!all.contains(left), "wording that should not be on a Mali car contract: " + left);
        }
    }

    @Test
    void theMaliMotoContractCarriesTheSkyersBrandAndItsOwnTerms() throws Exception {
        jdbc.update("update countries set contract_template = 'ML-MOTO-1', legal_name = 'SKYERS' where code = 'ML'");
        String vehicle = id(postJson("/api/v1/vehicles", com.ndzela.admin.vehicle.VehicleApiTest.json("V-MOTO-1", "MOTO-1").replace("\"dailyRent\":23000", "\"dailyRent\":3950")
                .replaceAll("\\}\\s*$", ",\"vehicleType\":\"MOTO\"}"), maliManager).andExpect(status().isCreated()));
        String driver = id(createDriver(maliManager, DriverJson.create(vehicle, newCenter(maliManager, "Centre Mali"))).andExpect(status().isCreated()));
        String contractId = com.jayway.jsonpath.JsonPath.read(send(get("/api/v1/contracts?driverId=" + driver), maliManager).andReturn().getResponse().getContentAsString(), "$[0].id");

        byte[] pdf = send(get("/api/v1/contracts/" + contractId + "/pdf"), maliManager).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertTrue(pdf.length > 0, "the PDF is not empty");
        java.nio.file.Files.write(java.nio.file.Path.of("target/mali-moto-sample.pdf"), pdf);
        String all = textOf(pdf);
        assertTrue(all.contains("SKYERS"), "the company is Skyers");
        assertTrue(all.contains("3 950 FCFA"), "the daily rent");
        assertTrue(all.contains("23 700 FCFA"), "the caution");
        assertTrue(all.contains("9") && all.contains("Orange Money"), "the 9am Orange Money deadline");
        assertTrue(all.contains("18"), "the 18-month ownership transfer");
        assertTrue(all.contains("CECAM"), "the Malian arbitration chamber");
        assertTrue(all.contains("CONTRAT DE LOCATION DE LA MOTO"), "a moto contract is titled \"moto\", not \"véhicule\"");
        for (String left : new String[]{"NDZELA", "Libreville", "gabonais", "gabonaise", "au Gabon", "CONTRAT DE LOCATION DE VÉHICULE"}) {
            assertTrue(!all.contains(left), "Gabon or car wording left: " + left);
        }
    }

    private static String textOf(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        StringBuilder text = new StringBuilder();
        PdfTextExtractor extractor = new PdfTextExtractor(reader);
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            text.append(extractor.getTextFromPage(page)).append('\n');
        }
        return text.toString().replaceAll("\\s+", " ");
    }
}
