package net.augustus.ui.menu;

import java.util.Arrays;
import java.util.List;

public class DeveloperCreditsSection extends CreditsSection {

   @Override
   public List getMemberLines() {
      return Arrays.asList("§e路鸣泽_Zero", "§fSkidding...");
   }

   public DeveloperCreditsSection() {
      super("Developer");
   }
}
