package com.tonrui.erp;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * L1 自动化架构门禁（对应 01-technical-standards.md & 07-git-and-release-workflow.md）。
 */
class ArchitectureBoundaryTest {

    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.tonrui.erp");

    @Test
    void inventoryModuleMustNotDirectlyAccessMasterOrPlatformMappers() {
        noClasses()
                .that().resideInAPackage("..inventory..")
                .should().dependOnClassesThat().resideInAnyPackage("..master.mapper..", "..platform.mapper..", "..document.mapper..")
                .check(classes);
    }

    @Test
    void masterModuleMustNotDirectlyAccessInventoryOrPlatformMappers() {
        noClasses()
                .that().resideInAPackage("..master..")
                .should().dependOnClassesThat().resideInAnyPackage("..inventory.mapper..", "..platform.mapper..", "..document.mapper..")
                .check(classes);
    }

    @Test
    void entitiesMustNeverUseFloatingPointForMoneyOrQuantity() {
        fields()
                .that().areDeclaredInClassesThat().resideInAPackage("..entity..")
                .should().notHaveRawType(double.class)
                .andShould().notHaveRawType(Double.class)
                .andShould().notHaveRawType(float.class)
                .andShould().notHaveRawType(Float.class)
                .check(classes);
    }
}
