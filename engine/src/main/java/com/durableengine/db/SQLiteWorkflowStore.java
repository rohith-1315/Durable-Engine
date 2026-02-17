package com.durableengine.db;

import com.durableengine.StepStatus;
import com.durableengine.context.DurablePersistence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.sql.*;

/**
 * SQLite-based persistence layer for durable workflow execution.
 * Handles all database operations for storing and retrieving step results.
 */
public class SQLiteWorkflowStore implements DurablePersistence {
    private static final Logger logger = LoggerFactory.getLogger(SQLiteWorkflowStore.class);

    private final String dbPath;
    private static final Object DB_LOCK = new Object();

    public SQLiteWorkflowStore(String dbPath) {
        this.dbPath = dbPath;
    }

    @Override
    public void initialize() throws Exception {
        synchronized (DB_LOCK) {
            try (Connection conn = getConnection()) {
                try (Statement stmt = conn.createStatement()) {
                    // Create steps table
                    stmt.execute(
                            "CREATE TABLE IF NOT EXISTS workflow_steps (" +
                                    "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                                    "  workflow_id TEXT NOT NULL," +
                                    "  step_key TEXT NOT NULL," +
                                    "  sequence_id INTEGER NOT NULL," +
                                    "  status TEXT NOT NULL," +
                                    "  result TEXT," +
                                    "  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                                    "  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                                    "  UNIQUE(workflow_id, step_key)" +
                                    ")");

                    // Create index for quick lookups
                    stmt.execute("CREATE INDEX IF NOT EXISTS idx_workflow_id ON workflow_steps(workflow_id, step_key)");

                    // Create workflow metadata table
                    stmt.execute(
                            "CREATE TABLE IF NOT EXISTS workflows (" +
                                    "  workflow_id TEXT PRIMARY KEY," +
                                    "  sequence_counter INTEGER DEFAULT 0," +
                                    "  status TEXT DEFAULT 'RUNNING'," +
                                    "  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                                    "  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                                    ")");
                }
                conn.commit();
                logger.info("Database initialized successfully at: {}", dbPath);
            }
        }
    }

    @Override
    public void saveStepResult(String workflowId, String stepKey, long sequenceId, String serializedResult, StepStatus status) throws Exception {
        synchronized (DB_LOCK) {
            try (Connection conn = getConnection()) {
                // Ensure workflow exists
                ensureWorkflowExists(conn, workflowId);

                // Insert or update step result
                String sql = "INSERT OR REPLACE INTO workflow_steps " +
                        "(workflow_id, step_key, sequence_id, status, result, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)";

                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, workflowId);
                    pstmt.setString(2, stepKey);
                    pstmt.setLong(3, sequenceId);
                    pstmt.setString(4, status.getValue());
                    pstmt.setString(5, serializedResult);
                    pstmt.executeUpdate();
                }

                conn.commit();
                logger.debug("Saved step result: workflowId={}, stepKey={}, status={}", workflowId, stepKey, status);
            } catch (SQLException e) {
                logger.error("Error saving step result", e);
                throw new Exception("Failed to save step result: " + e.getMessage(), e);
            }
        }
    }

    @Override
    public String getStepResult(String workflowId, String stepKey) throws Exception {
        synchronized (DB_LOCK) {
            try (Connection conn = getConnection()) {
                String sql = "SELECT result FROM workflow_steps WHERE workflow_id = ? AND step_key = ?";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, workflowId);
                    pstmt.setString(2, stepKey);

                    try (ResultSet rs = pstmt.executeQuery()) {
                        if (rs.next()) {
                            return rs.getString("result");
                        }
                    }
                }
                return null;
            }
        }
    }

    @Override
    public boolean hasStepExecuted(String workflowId, String stepKey) throws Exception {
        synchronized (DB_LOCK) {
            try (Connection conn = getConnection()) {
                String sql = "SELECT COUNT(*) FROM workflow_steps WHERE workflow_id = ? AND step_key = ? AND status = ?";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, workflowId);
                    pstmt.setString(2, stepKey);
                    pstmt.setString(3, StepStatus.COMPLETED.getValue());

                    try (ResultSet rs = pstmt.executeQuery()) {
                        if (rs.next()) {
                            return rs.getInt(1) > 0;
                        }
                    }
                }
                return false;
            }
        }
    }

    @Override
    public StepStatus getStepStatus(String workflowId, String stepKey) throws Exception {
        synchronized (DB_LOCK) {
            try (Connection conn = getConnection()) {
                String sql = "SELECT status FROM workflow_steps WHERE workflow_id = ? AND step_key = ?";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, workflowId);
                    pstmt.setString(2, stepKey);

                    try (ResultSet rs = pstmt.executeQuery()) {
                        if (rs.next()) {
                            return StepStatus.fromString(rs.getString("status"));
                        }
                    }
                }
                return StepStatus.PENDING;
            }
        }
    }

    @Override
    public void markStepAsRunning(String workflowId, String stepKey, long sequenceId) throws Exception {
        synchronized (DB_LOCK) {
            try (Connection conn = getConnection()) {
                ensureWorkflowExists(conn, workflowId);

                String sql = "INSERT OR REPLACE INTO workflow_steps " +
                        "(workflow_id, step_key, sequence_id, status, updated_at) " +
                        "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)";

                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, workflowId);
                    pstmt.setString(2, stepKey);
                    pstmt.setLong(3, sequenceId);
                    pstmt.setString(4, StepStatus.RUNNING.getValue());
                    pstmt.executeUpdate();
                }

                conn.commit();
                logger.debug("Marked step as running: workflowId={}, stepKey={}", workflowId, stepKey);
            }
        }
    }

    @Override
    public void clearWorkflow(String workflowId) throws Exception {
        synchronized (DB_LOCK) {
            try (Connection conn = getConnection()) {
                try (PreparedStatement pstmt = conn.prepareStatement(
                        "DELETE FROM workflow_steps WHERE workflow_id = ?")) {
                    pstmt.setString(1, workflowId);
                    pstmt.executeUpdate();
                }

                try (PreparedStatement pstmt = conn.prepareStatement(
                        "DELETE FROM workflows WHERE workflow_id = ?")) {
                    pstmt.setString(1, workflowId);
                    pstmt.executeUpdate();
                }

                conn.commit();
                logger.info("Cleared workflow: {}", workflowId);
            }
        }
    }

    @Override
    public long getHighestSequenceId(String workflowId) throws Exception {
        synchronized (DB_LOCK) {
            try (Connection conn = getConnection()) {
                String sql = "SELECT MAX(sequence_id) as max_seq FROM workflow_steps WHERE workflow_id = ?";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, workflowId);

                    try (ResultSet rs = pstmt.executeQuery()) {
                        if (rs.next()) {
                            return rs.getLong("max_seq");
                        }
                    }
                }
                return 0;
            }
        }
    }

    private void ensureWorkflowExists(Connection conn, String workflowId) throws SQLException {
        String sql = "INSERT OR IGNORE INTO workflows (workflow_id) VALUES (?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, workflowId);
            pstmt.executeUpdate();
        }
    }

    private Connection getConnection() throws SQLException {
        // Create parent directories if they don't exist
        File dbFile = new File(dbPath);
        dbFile.getParentFile().mkdirs();

        String url = "jdbc:sqlite:" + dbPath;
        Connection conn = DriverManager.getConnection(url);
        conn.setAutoCommit(false);
        return conn;
    }
}
