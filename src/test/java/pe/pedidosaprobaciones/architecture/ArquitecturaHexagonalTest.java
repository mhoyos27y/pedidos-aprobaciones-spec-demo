package pe.pedidosaprobaciones.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import java.time.LocalDateTime;
import java.util.Date;

/** Reglas de la arquitectura hexagonal (Constitución, Principio III; research R15). */
@AnalyzeClasses(
    packages = "pe.pedidosaprobaciones",
    importOptions = {
      ImportOption.DoNotIncludeTests.class,
      ArquitecturaHexagonalTest.ExcluirCodigoGenerado.class
    })
class ArquitecturaHexagonalTest {

  /** El código generado desde OpenAPI no se analiza: no se edita a mano (Principio I). */
  static final class ExcluirCodigoGenerado implements ImportOption {
    @Override
    public boolean includes(Location location) {
      return !location.contains("/adapter/in/rest/api/")
          && !location.contains("/adapter/in/rest/model/")
          && !location.contains("/org/openapitools/");
    }
  }

  @ArchTest
  static final ArchRule DOMINIO_NO_DEPENDE_DE_FRAMEWORKS =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "jakarta.persistence..",
              "com.fasterxml.jackson..",
              "tools.jackson..");

  @ArchTest
  static final ArchRule DOMINIO_NO_DEPENDE_DE_APPLICATION_NI_INFRASTRUCTURE =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..application..", "..infrastructure..");

  @ArchTest
  static final ArchRule APPLICATION_NO_DEPENDE_DE_INFRASTRUCTURE =
      noClasses()
          .that()
          .resideInAPackage("..application..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..infrastructure..")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule ENTIDADES_JPA_SOLO_EN_PERSISTENCIA =
      noClasses()
          .that()
          .resideOutsideOfPackage("..infrastructure..persistence..")
          .should()
          .dependOnClassesThat()
          .areAnnotatedWith(Entity.class)
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule CADA_CASO_DE_USO_IMPLEMENTA_UN_PUERTO_DE_ENTRADA =
      classes()
          .that()
          .resideInAPackage("..application.usecase..")
          .and()
          .haveSimpleNameEndingWith("Service")
          .should(implementarExactamenteUnPuertoDeEntrada())
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule DOMINIO_SIN_DOUBLE_NI_FLOAT =
      noFields()
          .that()
          .areDeclaredInClassesThat()
          .resideInAPackage("..domain..")
          .should()
          .haveRawType(double.class)
          .orShould()
          .haveRawType(float.class)
          .orShould()
          .haveRawType(Double.class)
          .orShould()
          .haveRawType(Float.class);

  @ArchTest
  static final ArchRule SIN_FECHAS_LOCALES_NI_JAVA_UTIL_DATE =
      noClasses()
          .should()
          .dependOnClassesThat()
          .areAssignableTo(LocalDateTime.class)
          .orShould()
          .dependOnClassesThat()
          .areAssignableTo(Date.class);

  private static ArchCondition<JavaClass> implementarExactamenteUnPuertoDeEntrada() {
    return new ArchCondition<>("implementar exactamente un puerto de application.port.in") {
      @Override
      public void check(JavaClass clase, ConditionEvents events) {
        long puertos =
            clase.getRawInterfaces().stream()
                .filter(i -> i.getPackageName().contains(".application.port.in"))
                .count();
        if (puertos != 1) {
          events.add(
              SimpleConditionEvent.violated(
                  clase,
                  clase.getName()
                      + " implementa "
                      + puertos
                      + " puertos de entrada (se espera 1)"));
        }
      }
    };
  }
}
