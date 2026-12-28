package judahzone.jnajack;

import static judahzone.jnajack.JackHelper.portsIOToJack;
import static judahzone.jnajack.JackHelper.portsTypeToJack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.jaudiolibs.jnajack.Jack;
import org.jaudiolibs.jnajack.JackClient;
import org.jaudiolibs.jnajack.JackException;
import org.jaudiolibs.jnajack.JackPort;
import org.jaudiolibs.jnajack.JackPortFlags;
import org.jaudiolibs.jnajack.JackPortType;

import judahzone.api.AudioEngine.Connect;
import judahzone.api.AudioEngine.Query;
import judahzone.api.AudioEngine.Request;
import judahzone.api.AudioEngine.Type;
import judahzone.api.AudioEngine.Wrapper;
import judahzone.util.RTLogger;
import judahzone.util.Threads;

public class JackRequests extends ArrayList<Object> {

	private final ZoneJackClient zone;
	private final JackClient jackclient;

	public JackRequests(ZoneJackClient zone) {
		this.zone = zone;
		this.jackclient = zone.getJackclient();
	}

	public void process(Object o) {
		try {
    		if (o instanceof Request req) {
    			zone.registerPort(req);
    		}
    		else if (o instanceof Connect con) {
    			connect(((JackPort)con.localPort().port()).getName(), con.regEx(), con);
    		} else if (o instanceof Query query) {
    			JackPortType type = portsTypeToJack(query.type());
    			EnumSet<JackPortFlags> flags = portsIOToJack(query.dir());
    			List<String> ports = new ArrayList<>();

    			for (String name : Jack.getInstance().getPorts(jackclient, null, type, flags)) {
    				ports.add(name);
    			}
    			Threads.execute(()-> query.callback().queried(
						query.type() == judahzone.api.AudioEngine.Type.AUDIO ? ports : null,
						query.type() == judahzone.api.AudioEngine.Type.MIDI ? ports : null));

    		} else if (o instanceof Wrapper p) {
    			JackPort port = (JackPort)p.port();
    			boolean audio = port.getType() == JackPortType.AUDIO;
    			String source = audio ? p.name() : port.getName();
    			String destination = audio ? port.getName() : p.name();
    			Jack.getInstance().disconnect(jackclient, source, destination);
    			jackclient.unregisterPort(port);
    		}
		} catch (JackException e) {
			RTLogger.warn(o.toString(), e);
		}
	}

	public void process() {
		if (isEmpty())
			return;
		Object o = getFirst();
		process(o);
		removeFirst();
	}

	private void connect(String source, String destination, Connect con)
			throws JackException {

		if (source == null || destination == null) {
			RTLogger.log(this, "Skipping connect from " + source + " to " + destination);
			return;
		}
		RTLogger.debug(this, "connecting " + source + " to " + destination);
		if (con.type() == Type.MIDI) {
			try {
				Jack.getInstance().connect(jackclient, source, destination);
			} catch (JackException e) {
    			String[] regex =  Jack.getInstance().getPorts(jackclient, destination, JackPortType.MIDI, JackHelper.INS);
    			if (regex.length == 0)
    				throw new JackException("Nothing: " + destination + " -- " + con);
    			Jack.getInstance().connect(jackclient, source, regex[0]);
			}
		}
		else
			try {
				Jack.getInstance().connect(jackclient, destination, source);
			} catch (JackException e) {
    			String[] regex =  Jack.getInstance().getPorts(jackclient, destination, JackPortType.AUDIO, JackHelper.OUTS);
    			if (regex.length == 0)
    				throw new JackException("Nothing: " + destination + " -- " + con);
    			for (int i = 0; i < regex.length; i++) {
    				if (regex[i].contains("right") && source.contains("right"))
						Jack.getInstance().connect(jackclient, regex[i], source);
					if (regex[i].contains("left") && source.contains("left"))
						Jack.getInstance().connect(jackclient, regex[i], source);
    			}
			}
		if (con.callback() != null)
			Threads.execute(() -> con.callback().connected(con));
	}

}
