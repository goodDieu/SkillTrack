package com.skilltrack.config;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface ConnectionProvider {
  Connection openConnection() throws SQLException;
}
