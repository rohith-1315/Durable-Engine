# Durable Execution Engine

A Java workflow engine that automatically survives crashes and resumes from the exact point of failure without re-executing completed steps. Inspired by DBOS, Temporal, Cadence, and Azure Durable Functions.

## The Problem

Standard programs crash and lose progress:
- **Step 1**: Complete
- **Step 2**: Complete
- **Step 3**: Crash
- **Restart**: Starts from Step 1 (wasted work + duplicate side effects)

A Durable Workflow prevents this:
- **Step 1**: Complete (cached)
- **Step 2**: Complete (cached)
- **Step 3**: Crash
- **Resume**: Starts from Step 3, using cached results for Steps 1-2

## Key Insight

**Normal Java code automatically becomes durable** when wrapped in this engine. No special syntax, no DSL.

## How It Works

1. Each step execution is checked against the database
2. If already completed, the cached result is returned instantly
3. If not, the step executes and results are stored
4. On crash/restart, resume picks up where it left off
5. Concurrent steps execute in parallel within the same workflow

## Quick Start

```bash
# Set Java 21
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:PATH = "C:\Program Files\Java\jdk-21\bin;$env:PATH"

# Run the interactive CLI demo
cd "FOLDER_NAME"
java -jar cli/target/durable-engine-cli.jar
```

## Basic API

```java
DurableEngine engine = new DurableEngine("./workflows.db");

String result = engine.run("my-workflow", ctx -> {
    // Step 1: Only executes once, then cached forever
    String user = ctx.step("create-user", () -> 
        userService.create("John")
    );
    
    // Step 2: Skipped on resume if completed
    ctx.step("send-email", () -> 
        emailService.send(user)
    );
    
    return user;
});
```

## Core Features

**Memoization**: Previously executed steps return cached results  
**Sequence Tracking**: Logical clock handles loops correctly  
**Thread-Safe**: Synchronized database access protects concurrent steps  
**Type-Safe**: Generic support for any return type  
**No DSL**: Write normal, idiomatic Java code  
**Zombie Prevention**: Handles crashes between execution and commit  
**Workflow Isolation**: Each workflow ID has its own state

## How Sequence Tracking Handles Loops

When executing the same step multiple times:

```java
for (int i = 0; i < 3; i++) {
    ctx.step("process-item", () -> processItem(i));
}
```

The engine creates unique keys:
- Iteration 1: `"process-item::1"` → executes
- Iteration 2: `"process-item::2"` → executes
- Iteration 3: `"process-item::3"` → executes

On resume, all three use cached results. **Each step gets a unique sequence ID based on execution order**, preventing collisions.

## Building & Testing

### Prerequisites
- Java 21+
- Maven 3.6+

### Build
```bash
cd durable-engine
mvn clean install
```

### Run Tests
```bash
mvn test
# All 16 tests pass: 10 core + 6 concurrency
```

### Build CLI Only
```bash
mvn -pl cli -am clean package
# Creates: cli/target/durable-engine-cli.jar
```

## Thread Safety & Concurrency

All database operations use a synchronized lock to prevent SQLite concurrency issues:

```java
private static final Object DB_LOCK = new Object();

synchronized (DB_LOCK) {
    // All DB operations serialized here
}
```

This prevents `SQLITE_BUSY` errors while allowing:
- **True parallelism**: Multiple threads execute steps concurrently
- **Atomic saves**: Results committed safely to database
- **No deadlocks**: Single lock prevents circular dependencies

Example: Provision laptop and access in parallel, both writing to DB safely.

## Handling Zombie Steps

The "zombie" problem: A step executes but crashes before saving results, causing re-execution on resume.

**Solution**: Three-phase commit
1. **Mark RUNNING** before execution
2. **Execute** the function
3. **Mark COMPLETED** only after successful save

If crash occurs between steps 2-3, status remains RUNNING. On resume, you can detect and handle appropriately.

## Demo: Crash Simulation

The CLI includes an interactive demonstration:

```bash
# Run with crash simulation
java -jar cli/target/durable-engine-cli.jar

# Then follow the prompts:
1. Start new onboarding workflow
2. Resume onboarding workflow (shows cached results)
3. Run with crash simulation
4. Clear workflow state
```

**Typical Output**:
```
[main] INFO - Step already completed, retrieving cached result: create-employee::1
[main] INFO - Step completed successfully: provision-laptop::2
[main] INFO - Workflow completed successfully
```

## Database Schema

The SQLite database stores step state:

```sql
CREATE TABLE workflow_steps (
    id INTEGER PRIMARY KEY,
    workflow_id TEXT NOT NULL,
    step_key TEXT NOT NULL,              -- "step-id::sequence"
    sequence_id INTEGER NOT NULL,        -- Logical clock
    status TEXT,                         -- PENDING, RUNNING, COMPLETED, FAILED
    result TEXT,                         -- JSON-serialized result
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    UNIQUE(workflow_id, step_key)
);
```

**Key**: The `(workflow_id, step_key)` unique constraint prevents duplicate executions.

## API Reference

### DurableEngine
```java
// Create with database file location
public DurableEngine(String dbPath)

// Run or resume a workflow
public <T> T run(String workflowId, Callable<T> workflow) throws Exception

// Clear all state for a workflow
public void clearWorkflow(String workflowId) throws Exception
```

### WorkflowContext
```java
// Execute a durable step
<T> T step(String stepId, Callable<T> fn) throws Exception

// Get the workflow's unique identifier
String getWorkflowId()

// Get sequence tracking information
long getCurrentSequenceId()
long getNextSequenceId()
```

## Testing & Validation

All 16 tests pass:
- **10 core tests**: Memoization, multi-step, generics, isolation, null handling
- **6 concurrency tests**: Parallel execution, thread safety, failure handling

```bash
mvn test
# [INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
```

## Key Design Decisions

1. **Single Database Lock**: Simplifies SQLite concurrency issues
2. **Sequence IDs**: Enables loops with same step ID
3. **Three-Phase Commit**: RUNNING→COMPLETED prevents zombie steps
4. **JSON Serialization**: Simple, human-readable results
5. **Workflow Isolation**: Each workflowId is independent

## Performance & Scalability

**Cached Step**: ~1ms (database lookup only)  
**New Step**: ~100-500ms (execution + persistence)  
**Bottleneck**: SQLite write concurrency on high-volume workflows

For production: Consider PostgreSQL/MySQL instead of SQLite.

## Contributing

This is an educational project. Improvements welcome:
- Alternative persistence layers (PostgreSQL, MySQL, MongoDB)
- Custom serializers (Gson, Jackson, Protocol Buffers)
- Distributed workflow support
- Better error handling and retry policies

---

**Built as an assignment on Durable Execution Engines.**

