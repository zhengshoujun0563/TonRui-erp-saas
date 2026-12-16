package com.shengyitong.erp;

import com.shengyitong.erp.system.service.DocTypeCatalog;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocTypeCatalogTest {

    @Test
    void presetDocumentTypesKeepStableCodes() {
        Set<String> enumCodes = new HashSet<>();
        Set<String> internals = new HashSet<>();
        for (DocTypeCatalog.Entry entry : DocTypeCatalog.entries()) {
            assertTrue(enumCodes.add(entry.enumCode()), entry.enumCode());
            if (entry.internalType() != null) {
                assertTrue(internals.add(entry.internalType()), entry.internalType());
            }
        }
        DocTypeCatalog.Entry order = DocTypeCatalog.byInternal("PO");
        assertEquals("PurchaseOrder-BLUE", order.enumCode());
        assertTrue(order.postingGate());
        assertEquals("PUR_RECEIPT", DocTypeCatalog.byEnumCode("GoodsReceipt-BLUE").internalType());
        assertEquals("PUR_RETURN", DocTypeCatalog.byEnumCode("GoodsReceipt-RED").internalType());
        assertTrue(DocTypeCatalog.byInternal("FIN_PAYMENT").postingGate());
        assertTrue(DocTypeCatalog.byInternal("FIN_PRE_AP_OFFSET").postingGate());
        assertTrue(DocTypeCatalog.byInternal("INV_OTHER_IN").postingGate());
        assertFalse(DocTypeCatalog.byEnumCode("ArapApply").postingGate());
    }
}
