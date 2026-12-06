cask "taxilane" do
  arch arm: "arm64", intel: "x64"

  version "@VERSION@"
  sha256 arm:   "@SHA256_ARM@",
         intel: "@SHA256_INTEL@"

  url "https://github.com/CiroFeliu/Taxilane/releases/download/v#{version}/Taxilane-#{version}-#{arch}.dmg"
  name "Taxilane"
  desc "Worktree layer for AI agents: provision, inspect and clean Git worktrees"
  homepage "https://taxilane.dev/"

  auto_updates false

  app "Taxilane.app"
  binary "#{appdir}/Taxilane.app/Contents/MacOS/Taxilane", target: "taxilane"
  binary "#{appdir}/Taxilane.app/Contents/app/resources/shogun", target: "shogun"

  zap quit:   "dev.taxilane",
      script: {
        executable: "/bin/sh",
        args:       [
          "-c",
          '[ -x "$0" ] && "$0" uninstall --yes || true',
          "#{appdir}/Taxilane.app/Contents/MacOS/Taxilane",
        ],
      },
      trash:  "~/.taxilane"
end
