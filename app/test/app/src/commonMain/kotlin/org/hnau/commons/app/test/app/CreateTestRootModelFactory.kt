package org.hnau.commons.app.test.app

import org.hnau.commons.app.model.app.RootModelFactory
import org.hnau.commons.app.model.file.File
import org.hnau.commons.app.model.file.plus
import org.hnau.commons.app.model.preferences.impl.FileBasedPreferences
import org.hnau.commons.app.test.app.model.RootModel
import org.hnau.commons.app.test.app.model.RootModelDependenciesInputs
import org.hnau.commons.app.test.app.model.toRootModelDependencies

fun createTestRootModelFactory(
    appFilesDir: File,
): RootModelFactory<RootModel.Skeleton, RootModel> = RootModelFactory(
    skeletonSerializer = RootModel.Skeleton.serializer(),
    createDefaultSkeleton = { RootModel.Skeleton() },
    createRootModel = { scope, skeleton ->
        RootModel(
            scope = scope,
            dependencies = RootModelDependenciesInputs(
                preferencesFactory = FileBasedPreferences.Factory(
                    preferencesFile = appFilesDir + "preferences.txt",
                ),
            ).toRootModelDependencies(),
            skeleton = skeleton,
        )
    },
    extractGoBackHandler = RootModel::goBackHandler,
)