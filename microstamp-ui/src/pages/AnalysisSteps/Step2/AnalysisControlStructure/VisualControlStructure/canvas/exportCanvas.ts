export type CanvasExportFormat = "png" | "png-transparent" | "jpeg" | "pdf";

interface CanvasSvg {
	svg: string;
	width: number;
	height: number;
}

async function renderCanvas(
	{ svg, width, height }: CanvasSvg,
	background: string | null
): Promise<HTMLCanvasElement> {
	const imageUrl = URL.createObjectURL(
		new Blob([svg], { type: "image/svg+xml;charset=utf-8" })
	);

	try {
		const image = new Image();
		await new Promise<void>((resolve, reject) => {
			image.onload = () => resolve();
			image.onerror = () => reject(new Error("Could not render the control structure."));
			image.src = imageUrl;
		});

		const resolutionScale = 2;
		const canvas = document.createElement("canvas");
		canvas.width = Math.ceil(width * resolutionScale);
		canvas.height = Math.ceil(height * resolutionScale);
		const context = canvas.getContext("2d");
		if (!context) throw new Error("Could not create an image export canvas.");
		if (background) {
			context.fillStyle = background;
			context.fillRect(0, 0, canvas.width, canvas.height);
		}
		context.drawImage(image, 0, 0, canvas.width, canvas.height);
		return canvas;
	} finally {
		URL.revokeObjectURL(imageUrl);
	}
}

function canvasToBlob(canvas: HTMLCanvasElement, type: string): Promise<Blob> {
	return new Promise((resolve, reject) => {
		canvas.toBlob(blob => {
			if (blob) resolve(blob);
			else reject(new Error("Could not create the control structure image."));
		}, type);
	});
}

export async function createControlStructureImageFile(svg: CanvasSvg): Promise<File> {
	const canvas = await renderCanvas(svg, "#ffffff");
	const blob = await canvasToBlob(canvas, "image/png");
	return new File([blob], "control-structure.png", { type: "image/png" });
}

export async function exportControlStructure(
	svg: CanvasSvg,
	format: CanvasExportFormat
): Promise<void> {
	const transparent = format === "png-transparent";
	const canvas = await renderCanvas(svg, transparent ? null : "#ffffff");
	const filename = format === "png-transparent"
		? "control-structure-transparent.png"
		: `control-structure.${format === "jpeg" ? "jpg" : format}`;

	if (format === "pdf") {
		const { jsPDF } = await import("jspdf");
		const orientation = canvas.width >= canvas.height ? "landscape" : "portrait";
		const pdf = new jsPDF({
			orientation,
			unit: "px",
			format: [canvas.width, canvas.height]
		});
		pdf.addImage(canvas.toDataURL("image/png"), "PNG", 0, 0, canvas.width, canvas.height);
		pdf.save(filename);
		return;
	}

	const mimeType = format === "jpeg" ? "image/jpeg" : "image/png";
	const blob = await canvasToBlob(canvas, mimeType);
	const url = URL.createObjectURL(blob);
	const link = document.createElement("a");
	link.href = url;
	link.download = filename;
	document.body.appendChild(link);
	link.click();
	link.remove();
	window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}
