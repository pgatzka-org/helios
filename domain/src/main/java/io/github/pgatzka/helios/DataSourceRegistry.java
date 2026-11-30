package io.github.pgatzka.helios;

import com.zaxxer.hikari.HikariDataSource;
import io.github.pgatzka.helios.properties.HeliosProperties;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

@Component
public class DataSourceRegistry implements DisposableBean {

    private final Map<String, HikariDataSource> dataSources = new LinkedHashMap<>();

    DataSourceRegistry(HeliosProperties properties) {
        properties.getInfoSources().forEach((name, config) -> {
            dataSources.put(name, new HikariDataSource(config));
        });
    }

    public HikariDataSource get(String name) {
        HikariDataSource dataSource = dataSources.get(name);
        if (dataSource == null) {
            throw new IllegalStateException("Missing configuration for info source '" + name + "'");
        }
        return dataSource;
    }

    @Override
    public void destroy() throws Exception {
        dataSources.values().forEach(HikariDataSource::close);
    }
}
