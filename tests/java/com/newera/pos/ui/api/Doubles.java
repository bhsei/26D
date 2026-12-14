package com.newera.pos.ui.api;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Small doubles for the controller tests: an object of an interface that answers what a test sets for each method and
 * a neutral value (null, 0, false, an empty Optional or list) for the others.
 */
final class Doubles {

    private Doubles() {
    }

    @SuppressWarnings("unchecked")
    static <T> T of(Class<T> type, Map<String, Function<Object[], Object>> answers) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            Function<Object[], Object> answer = answers.get(method.getName());
            if (answer != null) {
                return answer.apply(args == null ? new Object[0] : args);
            }
            Class<?> returned = method.getReturnType();
            if (returned == boolean.class) {
                return false;
            }
            if (returned.isPrimitive() && returned != void.class) {
                return 0;
            }
            if (returned == Optional.class) {
                return Optional.empty();
            }
            if (returned == List.class) {
                return List.of();
            }
            return null;
        });
    }
}
