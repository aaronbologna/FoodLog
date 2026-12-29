package com.aaron.foodlog.data

data class Macros(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
) {
    operator fun plus(o: Macros) = Macros(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat, fiber + o.fiber,
    )

    operator fun times(f: Double) = Macros(kcal * f, protein * f, carbs * f, fat * f, fiber * f)

    operator fun div(d: Double) = if (d == 0.0) Macros() else times(1.0 / d)

    companion object {
        fun of(f: Food) = Macros(f.kcal, f.protein, f.carbs, f.fat, f.fiber)
    }
}

object MacroCalc {
    /**
     * Macros per base amount (Food.baseAmount of Food.unit) for every food. Assemblies roll up
     * their components recursively (assemblies can contain other assemblies); cycles contribute
     * zero instead of looping.
     */
    fun computeAll(foods: List<Food>, comps: List<AssemblyComponent>): Map<Long, Macros> {
        val byId = foods.associateBy { it.id }
        val compsBy = comps.groupBy { it.assemblyId }
        val memo = HashMap<Long, Macros>()

        fun calc(id: Long, stack: Set<Long>): Macros {
            memo[id]?.let { return it }
            val f = byId[id] ?: return Macros()
            if (!f.isAssembly) return Macros.of(f).also { memo[id] = it }
            if (id in stack) return Macros()
            // Component quantity is in the component's own unit; convert to multiples of its base.
            val total = compsBy[id].orEmpty().fold(Macros()) { acc, c ->
                val childBase = byId[c.componentId]?.safeBase ?: 1.0
                acc + calc(c.componentId, stack + id) * (c.servings / childBase)
            }
            val perBase = total * (f.safeBase / f.batchServings.coerceAtLeast(0.0001))
            return perBase.also { memo[id] = it }
        }

        foods.forEach { calc(it.id, emptySet()) }
        return memo
    }

    /** True if [start] is, or transitively contains, [target]. Used to stop an assembly containing itself. */
    fun contains(start: Long, target: Long, children: Map<Long, List<Long>>): Boolean {
        val seen = HashSet<Long>()
        val stack = ArrayDeque<Long>().apply { add(start) }
        while (stack.isNotEmpty()) {
            val cur = stack.removeLast()
            if (cur == target) return true
            if (!seen.add(cur)) continue
            children[cur]?.let { stack.addAll(it) }
        }
        return false
    }
}
