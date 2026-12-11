package org.hnau.commons.gen.common

import kotlin.reflect.KClass

class AnnotationInfo(
    annotationClass: KClass<*>,
) {

    val nameWithPackage: String = requireNotNull(annotationClass.qualifiedName)

    val simpleName: String = requireNotNull(annotationClass.simpleName)
}
