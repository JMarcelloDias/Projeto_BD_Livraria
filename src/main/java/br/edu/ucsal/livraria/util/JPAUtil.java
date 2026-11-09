package br.edu.ucsal.livraria.util;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;
import javax.persistence.SharedCacheMode;
import javax.persistence.ValidationMode;
import javax.persistence.spi.ClassTransformer;
import javax.persistence.spi.PersistenceUnitInfo;
import javax.persistence.spi.PersistenceUnitTransactionType;
import javax.sql.DataSource;
import org.hibernate.jpa.HibernatePersistenceProvider;

public class JPAUtil {

    private static final String PERSISTENCE_UNIT_NAME = "livrariaPU";
    private static EntityManagerFactory emf;

    static {
        try {
            // 1. Tenta inicializar pelo persistence.xml padrão (Funciona no JDK 8 / Eclipse)
            emf = Persistence.createEntityManagerFactory(PERSISTENCE_UNIT_NAME);
        } catch (Throwable ex) {
            // 2. Fallback para contornar o bug cvc-elt.1.a do Hibernate 5.2 no Java 21/25 do VS Code
            System.out.println("[AVISO] Contornando bug de XSD do Java 25+ no Hibernate 5.2...");
            try {
                emf = criarFactoryProgramaticamente();
            } catch (Throwable ex2) {
                System.err.println("Erro crítico ao inicializar o EntityManagerFactory: " + ex2);
                throw new ExceptionInInitializerError(ex2);
            }
        }
    }

    private static EntityManagerFactory criarFactoryProgramaticamente() {
        Properties props = new Properties();
        
        // =========================================================================
        // SE USAR POSTGRESQL, DEIXE ESTAS 5 LINHAS ATIVAS (Ajuste sua senha se precisar):
        // =========================================================================
        props.put("javax.persistence.jdbc.driver", "org.postgresql.Driver");
        props.put("javax.persistence.jdbc.url", "jdbc:postgresql://localhost:5432/livraria_oltp");
        props.put("javax.persistence.jdbc.user", "postgres");
        props.put("javax.persistence.jdbc.password", "postgre");
        props.put("hibernate.dialect", "org.hibernate.dialect.PostgreSQL95Dialect");

        // =========================================================================
        // (OU, SE ESTIVER USANDO MYSQL, COMENTE AS 5 ACIMA E DESCOMENTE ESTAS 5 ABAIXO):
        // =========================================================================
        /*
        props.put("javax.persistence.jdbc.driver", "com.mysql.cj.jdbc.Driver");
        props.put("javax.persistence.jdbc.url", "jdbc:mysql://localhost:3306/livraria_oltp?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        props.put("javax.persistence.jdbc.user", "root");
        props.put("javax.persistence.jdbc.password", "root");
        props.put("hibernate.dialect", "org.hibernate.dialect.MySQL57Dialect");
        */

        props.put("hibernate.hbm2ddl.auto", "update");
        props.put("hibernate.show_sql", "true");
        props.put("hibernate.format_sql", "true");

        // Lista das entidades mapeadas
        List<String> classes = Arrays.asList(
            "br.edu.ucsal.livraria.model.Pessoa",
            "br.edu.ucsal.livraria.model.Cliente",
            "br.edu.ucsal.livraria.model.Livro"
        );

        PersistenceUnitInfo info = new PersistenceUnitInfo() {
            @Override public String getPersistenceUnitName() { return PERSISTENCE_UNIT_NAME; }
            @Override public String getPersistenceProviderClassName() { return HibernatePersistenceProvider.class.getName(); }
            @Override public PersistenceUnitTransactionType getTransactionType() { return PersistenceUnitTransactionType.RESOURCE_LOCAL; }
            @Override public List<String> getManagedClassNames() { return classes; }
            @Override public Properties getProperties() { return props; }
            @Override public String getPersistenceXMLSchemaVersion() { return "2.1"; }
            @Override public ClassLoader getClassLoader() { return Thread.currentThread().getContextClassLoader(); }
            @Override public boolean excludeUnlistedClasses() { return false; }
            @Override public DataSource getJtaDataSource() { return null; }
            @Override public DataSource getNonJtaDataSource() { return null; }
            @Override public List<String> getMappingFileNames() { return Collections.emptyList(); }
            @Override public List<java.net.URL> getJarFileUrls() { return Collections.emptyList(); }
            @Override public java.net.URL getPersistenceUnitRootUrl() { return null; }
            @Override public SharedCacheMode getSharedCacheMode() { return SharedCacheMode.UNSPECIFIED; }
            @Override public ValidationMode getValidationMode() { return ValidationMode.AUTO; }
            @Override public void addTransformer(ClassTransformer transformer) {}
            @Override public ClassLoader getNewTempClassLoader() { return null; }
        };

        return new HibernatePersistenceProvider().createContainerEntityManagerFactory(info, props);
    }

    public static EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public static void closeEntityManagerFactory() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
    }
}
