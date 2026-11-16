package att.service.base;

import att.context.DataTimeContext;

public interface BaseService<T> {
    default void preExecution(DataTimeContext<T> context) {
    }

    void execute(DataTimeContext<T> context);

    default void executeWithoutTransactional(DataTimeContext<T> context) {
    }
}