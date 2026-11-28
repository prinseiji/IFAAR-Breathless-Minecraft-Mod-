# Fix: Mistake.java build error

`LivingEntity.knockback` has a different signature in this version, so the Mistake bite no longer calls it (the bite still damages; it just does not push you back). Only `Mistake.java` changes.
