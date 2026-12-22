package net.augustus.ui.menu;

import java.util.Arrays;
import java.util.List;

public class ContributorCreditsSection extends CreditsSection {

   @Override
   public List getMemberLines() {
      return Arrays.asList("§e晚茶", "§fMusicPlayer", "§eDeepSeek,GLM,AndroidHarness", "§f超级贡献者");
   }

   public ContributorCreditsSection() {
      super("Contributor");
   }
}
