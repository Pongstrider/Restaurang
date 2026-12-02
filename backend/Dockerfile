FROM payara/server-full:6.2024.12-jdk21

# MySQL JDBC driver
ADD https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.3.0/mysql-connector-j-8.3.0.jar ${PAYARA_DIR}/glassfish/domains/domain1/lib/

# JDBC connection pool setup
COPY docker/post-boot-commands.asadmin ${POST_BOOT_FILE}

# Deploy the WAR
COPY target/schema-1.0-SNAPSHOT.war ${DEPLOY_DIR}/schema.war
