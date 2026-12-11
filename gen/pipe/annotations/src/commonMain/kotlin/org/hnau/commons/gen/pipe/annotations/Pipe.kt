package org.hnau.commons.gen.pipe.annotations

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class Pipe(
    val fromArguments: Boolean = false,
    val fromInputs: Boolean = false,
)
