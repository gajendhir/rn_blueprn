package info.dataspec.rnbluetprn.escpos.command.sdk;

public class Command {

	private static final byte ESC = 0x1B;
	private static final byte FS = 0x1C;
	private static final byte GS = 0x1D;
	private static final byte US = 0x1F;
	private static final byte DLE = 0x10;
	private static final byte DC4 = 0x14;
	private static final byte DC1 = 0x11;
	private static final byte SP = 0x20;
	private static final byte NL = 0x0A;
	private static final byte FF = 0x0C;
	public static final byte PIECE = (byte) 0xFF;
	public static final byte NUL = (byte) 0x00;
	
	// Printer initialization
	public static byte[] ESC_Init = new byte[] {ESC, '@' };
	
	/**
	 * Print commands
	 */
	// Print and line feed
	public static byte[] LF = new byte[] {NL};
	
	// Print and feed paper
	public static byte[] ESC_J = new byte[] {ESC, 'J', 0x00 };
	public static byte[] ESC_d = new byte[] {ESC, 'd', 0x00 };
	
	// Print self-test page
	public static byte[] US_vt_eot = new byte[] {US, DC1, 0x04 };
	
	// Buzzer command
    public static byte[] ESC_B_m_n = new byte[] {ESC, 'B', 0x00, 0x00 };
	
    // Paper cutter command
    public static byte[] GS_V_n = new byte[] {GS, 'V', 0x00 };
    public static byte[] GS_V_m_n = new byte[] {GS, 'V', 'B', 0x00 };
    public static byte[] GS_i = new byte[] {ESC, 'i' };
    public static byte[] GS_m = new byte[] {ESC, 'm' };
	
	/**
	 * Character setup commands
	 */
	// Set character right spacing
	public static byte[] ESC_SP = new byte[] {ESC, SP, 0x00 };
	
	// Set character print font format
	public static byte[] ESC_ExclamationMark = new byte[] {ESC, '!', 0x00 };
	
	// Set font double height & width
	public static byte[] GS_ExclamationMark = new byte[] {GS, '!', 0x00 };
	
	// Set reverse print mode
	public static byte[] GS_B = new byte[] {GS, 'B', 0x00 };
	
	// Enable/disable 90 degree rotation print
	public static byte[] ESC_V = new byte[] {ESC, 'V', 0x00 };
	
	// Select font type (primarily ASCII)
	public static byte[] ESC_M = new byte[] {ESC, 'M', 0x00 };
	
	// Enable/disable bold printing
	public static byte[] ESC_G = new byte[] {ESC, 'G', 0x00 };
	public static byte[] ESC_E = new byte[] {ESC, 'E', 0x00 };
	
	// Enable/disable upside-down printing
	public static byte[] ESC_LeftBrace = new byte[] {ESC, '{', 0x00 };
	
	// Set character underline height
	public static byte[] ESC_Minus = new byte[] {ESC, 45, 0x00 };
	
	// Character mode
	public static byte[] FS_dot = new byte[] {FS, 46 };
	
	// Chinese character mode
	public static byte[] FS_and = new byte[] {FS, '&' };
	
	// Set Chinese character printing mode
	public static byte[] FS_ExclamationMark = new byte[] {FS, '!', 0x00 };
	
	// Set Chinese character underline height
	public static byte[] FS_Minus = new byte[] {FS, 45, 0x00 };
	
	// Set Chinese character spacing
	public static byte[] FS_S = new byte[] {FS, 'S', 0x00, 0x00 };
	
	// Select character codepage
	public static byte[] ESC_t = new byte[] {ESC, 't', 0x00 };
	
	/**
	 * Layout formatting commands
	 */
	// Set default line spacing
	public static byte[] ESC_Two = new byte[] {ESC, 50}; 
	
	// Set line spacing
	public static byte[] ESC_Three = new byte[] {ESC, 51, 0x00 };
	
	// Set alignment mode
	public static byte[] ESC_Align = new byte[] {ESC, 'a', 0x00 };
	
	// Set left margin
	public static byte[] GS_LeftSp = new byte[] {GS, 'L', 0x00 , 0x00 };
	
	// Set absolute print position
	// Sets the current position at (nL + nH * 256) from the line start.
	// If the position is outside the printable area, this command is ignored.
	public static byte[] ESC_Absolute  = new byte[] {ESC, '$', 0x00, 0x00 };
	
	// Set relative print position
	public static byte[] ESC_Relative = new byte[] {ESC, 92, 0x00, 0x00 };
	
	// Set printable area width
	public static byte[] GS_W = new byte[] {GS, 'W', 0x00, 0x00 };
 
	/**
	 * Status commands
	 */
	// Real-time status transmission command
	public static byte[] DLE_eot = new byte[] {DLE, 0x04, 0x00 };
	
	// Real-time cash drawer pop command
	public static byte[] DLE_DC4 = new byte[] {DLE, DC4, 0x00, 0x00, 0x00 };
	
	// Standard cash drawer pop command
	public static byte[] ESC_p = new byte[] {ESC, 'p', 0x00, 0x00, 0x00 };
	
	/**
	 * Barcode configuration commands
	 */
	// Select HRI printing method
	public static byte[] GS_H = new byte[] {GS, 'H', 0x00 };
	
	// Set barcode height
	public static byte[] GS_h = new byte[] {GS, 'h', (byte) 0xa2 };
	
	// Set barcode width
	public static byte[] GS_w = new byte[] {GS, 'w', 0x00 };
	
	// Set HRI character font type
	public static byte[] GS_f = new byte[] {GS, 'f', 0x00 };
	
	// Barcode left offset command
	public static byte[] GS_x = new byte[] {GS, 'x', 0x00 };
	
	// Print barcode command
	public static byte[] GS_k = new byte[] {GS, 'k', 'A', FF };
 
	// QR code related commands		
    public static byte[] GS_k_m_v_r_nL_nH = new byte[] { ESC, 'Z', 0x03, 0x03, 0x08, 0x00, 0x00 };
	
}
