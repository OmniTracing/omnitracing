/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.util.transform;

/**
 * Raised when a transform template cannot be parsed or evaluated.
 *
 * <p>Extends {@link RuntimeException} here, whereas the internal original extended a
 * proprietary base class ({@code CeException}) that dragged in the whole
 * {@code rosenbridges-core} module. Call sites in this project either declare
 * {@code throws TransformException} and let it propagate, or catch {@link Exception}; both
 * work with unchecked semantics. Nothing in alerthub catches {@code CeException}
 * specifically, so dropping that hierarchy removes a dependency without changing behaviour.
 */
public class TransformException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public TransformException(String message) {
        super(message);
    }

    public TransformException(String message, Throwable cause) {
        super(message, cause);
    }
}
