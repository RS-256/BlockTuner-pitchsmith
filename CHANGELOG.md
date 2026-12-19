# v2.2.0-pitchsmith

## Added
- Continuous tuning (`continuous-tuning`, off by default); note blocks you place are tuned to the last note you selected in the tuning GUI, without opening it
  - toggle it with the new button in the tuning GUI or in the config screen
  - while it is on, right click a note block to open the tuning GUI and select another note, no `Ctrl` needed
  - on servers without BlockTuner, this needs `vanilla-click-tuning`
- Vanilla compatibility; tune note blocks on servers without BlockTuner
  - `vanilla-click-tuning` (off by default) sends ordinary right clicks until the note block reaches the selected note
  - `vanilla-clicks-per-tick` limits how many clicks are sent per tick, from 1 to 24 (default 24); set this to 1 on Paper-based servers
  - `force-vanilla-click-tuning` always tunes this way, even on servers with BlockTuner; deprecated, not recommended
- Support for mc26.4.1

## Fixed
- closing the tuning GUI with `Esc` did not save the settings changed in it and kept the MIDI device open
- in singleplayer, the integrated server could open the tuning GUI too
