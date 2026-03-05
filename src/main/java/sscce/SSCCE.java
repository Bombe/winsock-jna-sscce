package sscce;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.Structure.FieldOrder;
import com.sun.jna.platform.win32.Guid.GUID;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.Winsock2;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCall;
import com.sun.jna.win32.W32APIOptions;
import java.nio.ByteBuffer;
import java.util.Arrays;

public class SSCCE {

	public static void main(String... args) throws Exception {
		var winsocket = Native.load("ws2_32", Winsocket.class, W32APIOptions.ASCII_OPTIONS);
		var addressBytes = new byte[] { 0x00, 0x12, (byte) 0xf3, 0x30, 0x6d, (byte) 0x99 };

		var wsadata = new WSADATA();
		var result = winsocket.WSAStartup((short) 0x0202, wsadata);
		if (result != 0) {
			int lastError = winsocket.WSAGetLastError();
			throw new Exception("Cannot initialize winsock: " + lastError + " (" + getErrorMessage(lastError) + ")");
		}

		try {
			System.out.println(wsadata.highVersion);
			System.out.println(wsadata.lowVersion);
			System.out.println(new String(wsadata.description).trim());
			System.out.println(new String(wsadata.systemStatus).trim());

			var socket = winsocket.socket(Winsocket.AF_BTH, Winsocket.SOCK_STREAM, Winsocket.BTHPROTO_RFCOMM);
			if (socket == -1) {
				int lastError = winsocket.WSAGetLastError();
				throw new Exception("Cannot open socket: " + lastError + " (" + getErrorMessage(lastError) + ")");
			}
			System.out.println(socket);

			var socketAddress = new SOCKADDR_BTH();
			socketAddress.addressFamily = Winsocket.AF_BTH;
			socketAddress.address = ByteBuffer.wrap(new byte[Long.BYTES]).put(new byte[2]).put(addressBytes).flip().getLong();
			socketAddress.serviceClassId = GUID.fromString("03000000-0000-1000-8000-00805F9B34FB");
//			socketAddress.serviceClassId = GUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
			socketAddress.port = -1;
			result = winsocket.connect(socket, socketAddress, socketAddress.size);
			if (result == -1) {
				int lastError = winsocket.WSAGetLastError();
				throw new Exception("Cannot connect socket: " + lastError + " (" + getErrorMessage(lastError) + ")");
			}
			System.out.println(result);

			result = winsocket.closesocket(socket);
			System.out.println(result);
			int lastError = winsocket.WSAGetLastError();
			System.out.println(lastError);
			PointerByReference string = new PointerByReference();
			Kernel32.INSTANCE.FormatMessage(WinBase.FORMAT_MESSAGE_ALLOCATE_BUFFER | WinBase.FORMAT_MESSAGE_FROM_SYSTEM, Pointer.NULL, lastError, 0, string, 128, Pointer.NULL);
			System.out.println(new String(string.getValue().getCharArray(0, 128)));
			Kernel32.INSTANCE.LocalFree(string.getValue());
		} finally {
			result = winsocket.WSACleanup();
			if (result == -1) {
				System.out.println("error on cleanup: " + winsocket.WSAGetLastError());
			}
		}
	}

	private byte[] reverse(byte[] bytes) {
		byte[] result = Arrays.copyOf(bytes, bytes.length);
		for (int i = 0; i < bytes.length / 2; i++) {
			byte old = result[i];
			result[i] = result[bytes.length - i - 1];
			result[bytes.length - i - 1] = old;
		}
		return result;
	}

	private static String getErrorMessage(int lastError) {
		PointerByReference string = new PointerByReference();
		var outputLength = Kernel32.INSTANCE.FormatMessage(WinBase.FORMAT_MESSAGE_ALLOCATE_BUFFER | WinBase.FORMAT_MESSAGE_FROM_SYSTEM, Pointer.NULL, lastError, 0, string, 128, Pointer.NULL);
		String errorMessage = new String(string.getValue().getCharArray(0, outputLength));
		Kernel32.INSTANCE.LocalFree(string.getValue());
		return errorMessage.trim();
	}

	private interface Winsocket extends Winsock2, StdCall {

		int AF_UNSPEC = 0;
		int AF_INET = 2;
		int AF_IPX = 6;
		int AF_APPLETALK = 16;
		int AF_NETBIOS = 17;
		int AF_INET6 = 23;
		int AF_IRDA = 26;
		int AF_BTH = 32;

		int SOCK_STREAM = 1;
		int SOCK_DGRAM = 2;
		int SOCK_RAW = 3;
		int SOCK_RDM = 4;
		int SOCK_SEQPACKET = 5;

		int IPPROTO_ICMP = 1;
		int IPPROTO_IGMP = 2;
		int BTHPROTO_RFCOMM = 3;
		int IPPROTO_TCP = 6;
		int IPPROTO_UDP = 17;
		int IPPROTO_ICMPV6 = 58;
		int IPPROTO_RM = 113;

		int SD_BOTH = 2;

		int WSAStartup(short requestedVersion, WSADATA wsaData);
		int WSAGetLastError();
		int WSACleanup();

		int socket(int addressFamily, int type, int protocol);
		int connect(int socket, SOCKADDR_BTH name, int nameLength);
		int shutdown(int socket, int how);
		int closesocket(int socket);

	}

	@FieldOrder({ "highVersion", "lowVersion", "maxSockets", "maxDatagrams", "vendorInfo", "description", "systemStatus" })
	public static class WSADATA extends Structure {

		public short highVersion;
		public short lowVersion;
		public short maxSockets;
		public short maxDatagrams;
		public Pointer vendorInfo;
		public byte[] description = new byte[257];
		public byte[] systemStatus = new byte[129];

	}

	@FieldOrder({ "addressFamily", "padding", "address", "serviceClassId", "port" })
	public static class SOCKADDR_BTH extends Structure {

		int size = 36;
		public short addressFamily;
		public byte[] padding = new byte[6];
		public long address;
		public GUID serviceClassId;
		public int port;

	}

}
