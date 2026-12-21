export function shouldConfirmCanvasNavigation(
	currentMode: "forms" | "visual",
	nextMode: "forms" | "visual",
	canvasDirty: boolean
) {
	return currentMode === "visual" && nextMode === "forms" && canvasDirty;
}
