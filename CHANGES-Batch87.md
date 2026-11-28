# Fix: crash on Mistake spawn (StackOverflowError)

My `setDeltaMovement(Vec3)` override called `super.setDeltaMovement(double,double,double)`, which calls the Vec3 version again, so it looped forever. Now it calls the Vec3 version of super. The Ire had the same override (from Batch 82), so it would have crashed the same way: fixed too (`Ire.java` is your current repo file with that one line changed).
