package com.kodari.breathless.client;

/** Looks up a clip by its preview name (eli.IDLE, old.WALK, burst.BURNOUT) for /breathless preview. */
final class EliPreview {
   private EliPreview() {
   }

   static StagnatedAnims.Clip find(String name) {
      int dot = name.indexOf('.');
      if (dot < 0) {
         return null;
      }
      String kind = name.substring(0, dot);
      String field = name.substring(dot + 1);
      Class<?> owner = switch (kind) {
         case "eli" -> EliAnims.class;
         case "old" -> StagnatedAnims.class;
         case "burst" -> BurstAnims.class;
         default -> null;
      };
      if (owner == null) {
         return null;
      }
      try {
         Object value = owner.getField(field).get(null);
         return value instanceof StagnatedAnims.Clip clip ? clip : null;
      } catch (ReflectiveOperationException e) {
         return null;
      }
   }
}
