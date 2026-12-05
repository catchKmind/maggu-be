package com.maggu.maggu.global.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/*
 * H2로 검증할 수 없는 PostgreSQL/PostGIS 전용 기능(ON CONFLICT, geometry 등)을 테스트할 때 @Import한다.
 * @ServiceConnection이 datasource 설정을 컨테이너 값으로 덮어쓴다.
 * 테스트 클래스에 @AutoConfigureTestDatabase(replace = NONE)도 함께 붙여야 H2로 바뀌지 않는다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgisContainerConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgisContainer() {
        return new PostgreSQLContainer<>(
                DockerImageName.parse("postgis/postgis:16-3.4")
                        .asCompatibleSubstituteFor("postgres"));
    }
}
