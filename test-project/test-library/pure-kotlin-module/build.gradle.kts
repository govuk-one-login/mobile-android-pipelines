plugins {
    listOf(
        "uk.gov.pipelines.kotlin-lib-config",
    ).forEach {
        id(it)
    }
}

gds {
    abiValidation = true
}
