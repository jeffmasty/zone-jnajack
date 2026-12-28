package judahzone.jnajack;

import javax.sound.midi.MidiMessage;

import org.jaudiolibs.jnajack.JackPort;

public record JackMessage (MidiMessage midi, JackPort port) {

}
