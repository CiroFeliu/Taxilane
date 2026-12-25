allprojects {
    tasks.register("resolveEveryConfiguration") {
        val resolvable = provider { configurations.filter { it.isCanBeResolved } }
        doLast {
            resolvable.get().forEach { it.resolve() }
        }
    }
}
