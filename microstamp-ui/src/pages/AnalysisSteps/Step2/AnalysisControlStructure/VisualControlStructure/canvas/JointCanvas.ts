import { IComponentBorder, IComponentType } from "@interfaces/IStep2/IComponent";
import { componentTypeToSelectOption } from "@interfaces/IStep2/IComponent/Enums";
import { IConnectionStyle } from "@interfaces/IStep2/IConnection";
import { IInteractionType } from "@interfaces/IStep2/IInteraction/Enums";
import * as joint from "jointjs";
import {
	createConnectionCell,
	createDiagramCell,
	extractDiagramSnapshot,
	getDiagramData,
	getEndpointComponentClientId,
	normalizeConnectionInteractions,
	updateDiagramCell
} from "./diagramData";
import {
	createAnchorToolsView,
	highlightCell,
	getSideRatioAnchor,
	unhighlightCell
} from "./shapes";
import type {
	CanvasInitialData,
	ComponentData,
	ConnectionData,
	DiagramData,
	InteractionData
} from "../domain/types";
import type { IControlStructureAnchorDto } from "@interfaces/IStep2";
import {
	CANVAS_BACKGROUND_COLOR,
	CANVAS_GRID_COLOR,
	DEFAULT_COMPONENT_SIZE,
	getThemeColor
} from "./visualConstants";
import {
	ENVIRONMENT_CODE,
	ENVIRONMENT_NAME,
	FIRST_INTERACTION_CODE
} from "../domain/constants";
import { getCascadeDeletionPlan, getNextCode } from "../domain/rules";
import type { ConnectionEndpoints, HierarchyComponent } from "../domain/rules";
import type { SideRatioAnchor } from "./shapes";
import { DEFAULT_LINK_ANCHOR, getDefaultComponentPosition } from "./layoutDefaults";

export interface CanvasSnapshotItem {
	data: DiagramData;
	position?: { x: number; y: number };
	size?: { width: number; height: number };
	sourceAnchor?: IControlStructureAnchorDto;
	targetAnchor?: IControlStructureAnchorDto;
	sourceClientId?: string | null;
	targetClientId?: string | null;
}

export interface JointCanvasCallbacks {
	onSelectElement: (data: ComponentData) => void;
	onSelectLink: (data: ConnectionData) => void;
	onConnect: (connection: ConnectionData["connection"]) => void;
	onNodeMove: (snapshot: CanvasSnapshotItem[]) => void;
	onClearSelection: () => void;
	onDiagramChange: (snapshot: CanvasSnapshotItem[]) => void;
	onLayoutChange: () => void;
	onDomainChange: () => void;
	onEnvironmentIncludedChange: (included: boolean) => void;
	onZoomChange: (zoom: number) => void;
}

export interface JointCanvasApi {
	addComponent: (type: IComponentType, environmentIncluded: boolean) => void;
	applySelected: (data: DiagramData) => void;
	deleteSelected: () => void;
	clear: () => void;
	loadSnapshot: (snapshot: CanvasInitialData) => void;
	setZoom: (scale: number) => void;
	zoomBy: (delta: number) => void;
	resetView: () => void;
	getSnapshot: () => CanvasSnapshotItem[];
	exportSvg: () => { svg: string; width: number; height: number } | null;
	dispose: () => void;
}

function getExportStyles(source: SVGElement, target: SVGElement) {
	const styleProperties = [
		"fill",
		"fill-opacity",
		"stroke",
		"stroke-width",
		"stroke-dasharray",
		"stroke-linecap",
		"stroke-linejoin",
		"opacity",
		"font-family",
		"font-size",
		"font-weight",
		"text-anchor",
		"dominant-baseline",
		"display",
		"visibility"
	];
	const computed = getComputedStyle(source);
	styleProperties.forEach(property => {
		const value = computed.getPropertyValue(property);
		if (value) target.style.setProperty(property, value);
	});
}

function cloneSvgWithComputedStyles(source: SVGSVGElement): SVGSVGElement {
	const clone = source.cloneNode(true) as SVGSVGElement;
	const sourceElements = [source, ...Array.from(source.querySelectorAll("*"))]
		.filter((element): element is SVGElement => element instanceof SVGElement);
	const clonedElements = [clone, ...Array.from(clone.querySelectorAll("*"))]
		.filter((element): element is SVGElement => element instanceof SVGElement);

	sourceElements.forEach((element, index) => {
		const cloneElement = clonedElements[index];
		if (cloneElement) getExportStyles(element, cloneElement);
	});

	return clone;
}

function createClientId() {
	return crypto.randomUUID();
}

function getComponentRecords(graph: joint.dia.Graph): HierarchyComponent[] {
	return graph.getCells().flatMap(cell => {
		const data = getDiagramData(cell);
		return data?.kind === "component"
			? [{
					clientId: data.component.clientId,
					fatherClientId: data.component.fatherClientId,
					type: data.component.type
				}]
			: [];
	});
}

function getConnectionRecords(graph: joint.dia.Graph): ConnectionEndpoints[] {
	return graph.getCells().flatMap(cell => {
		const data = getDiagramData(cell);
		return data?.kind === "connection"
			? [{
					clientId: data.connection.clientId,
					sourceClientId: getEndpointComponentClientId(graph, cell, "source"),
					targetClientId: getEndpointComponentClientId(graph, cell, "target")
				}]
			: [];
	});
}

function removeDiagramCell(graph: joint.dia.Graph, cell: joint.dia.Cell): boolean {
	const data = getDiagramData(cell);
	if (data?.kind !== "component") {
		cell.remove();
		return false;
	}

	const plan = getCascadeDeletionPlan(
		getComponentRecords(graph),
		getConnectionRecords(graph),
		data.component.clientId
	);
	graph.getCells().forEach(candidate => {
		const candidateData = getDiagramData(candidate);
		if (
			(candidateData?.kind === "component" &&
				plan.componentIds.has(candidateData.component.clientId)) ||
			(candidateData?.kind === "connection" &&
				plan.connectionIds.has(candidateData.connection.clientId))
		) {
			candidate.remove();
		}
	});

	return plan.environmentIncluded;
}

function getNextDiagramCode(graph: joint.dia.Graph, prefix: "C" | "Cn") {
	const existingCodes = graph.getCells().flatMap(cell => {
		const data = getDiagramData(cell);
		return data?.kind === "component"
			? [data.component.code]
			: data?.kind === "connection"
				? [data.connection.code]
				: [];
	});
	return getNextCode(existingCodes, prefix);
}

export function createJointCanvas(
	host: HTMLElement,
	callbacks: JointCanvasCallbacks,
	paperHostClassName: string
): JointCanvasApi {
	const paperContainer = document.createElement("div");
	paperContainer.className = paperHostClassName;
	host.appendChild(paperContainer);

	const graph = new joint.dia.Graph({}, { cellNamespace: joint.shapes });

	const paper = new joint.dia.Paper({
		el: paperContainer,
		model: graph,
		width: host.clientWidth,
		height: host.clientHeight,
		anchorNamespace: {
			...joint.anchors,
			sideRatio: (
				endView: joint.dia.CellView,
				magnet: SVGElement,
				reference: joint.g.Point | SVGElement,
				args: SideRatioAnchor
			) => getSideRatioAnchor(endView, magnet, reference, args)
		},
		gridSize: 10,
		drawGrid: { name: "dot", args: { color: getThemeColor(CANVAS_GRID_COLOR), gap: 10 } },
		background: { color: getThemeColor(CANVAS_BACKGROUND_COLOR) },
		defaultConnectionPoint: { name: "boundary", args: { perpendicular: false } },
		defaultAnchor: DEFAULT_LINK_ANCHOR,
		linkPinning: false,
		defaultRouter: { name: "normal" },
		defaultConnector: { name: "rounded", args: { radius: 8 } },
		validateConnection: (sourceView, _sourceMagnet, targetView) =>
			sourceView !== targetView &&
			sourceView.model.isElement() &&
			targetView.model.isElement(),
		defaultLink: () => {
			const interactions: InteractionData[] = [{
				clientId: createClientId(),
				code: FIRST_INTERACTION_CODE,
				name: "",
				interactionType: IInteractionType.COMMUNICATION_CHANNEL
			}];
			const data: ConnectionData = {
				kind: "connection",
				connection: {
					clientId: createClientId(),
					code: getNextDiagramCode(graph, "Cn"),
					style: IConnectionStyle.SOLID,
					interactions
				}
			};
			return createConnectionCell(data.connection);
		},
		cellViewNamespace: joint.shapes,
		interactive: cellView =>
			cellView.model.isLink() ? { vertexAdd: true, labelMove: true } : true
	});

	let selectedCell: joint.dia.Cell | null = null;
	let scale = 1;
	let panning = false;
	let panStartX = 0;
	let panStartY = 0;
	let translateX = 0;
	let translateY = 0;

	const getSnapshot = (): CanvasSnapshotItem[] =>
		graph.getCells().flatMap(cell => {
			const item = extractDiagramSnapshot(cell);
			if (!item) return [];
			return [{
				...item,
				sourceClientId: item.data.kind === "connection"
					? getEndpointComponentClientId(graph, cell, "source")
					: undefined,
				targetClientId: item.data.kind === "connection"
					? getEndpointComponentClientId(graph, cell, "target")
					: undefined
			}];
		});
	const getLayoutKey = () => JSON.stringify(getSnapshot().map(item =>
		item.data.kind === "component"
			? {
					clientId: item.data.component.clientId,
					position: item.position,
					size: item.size
				}
			: {
					clientId: item.data.connection.clientId,
					sourceAnchor: item.sourceAnchor,
					targetAnchor: item.targetAnchor,
					interactions: item.data.connection.interactions.map(interaction => ({
						clientId: interaction.clientId,
						labelPosition: interaction.labelPosition
					}))
				}
	));
	let suppressLayoutTracking = false;
	let lastLayoutKey = getLayoutKey();
	const notifyLayoutChange = () => {
		const currentLayoutKey = getLayoutKey();
		if (!suppressLayoutTracking && currentLayoutKey !== lastLayoutKey) {
			callbacks.onLayoutChange();
		}
		lastLayoutKey = currentLayoutKey;
	};
	const notifyDiagramChange = () => callbacks.onDiagramChange(getSnapshot());
	const clearSelection = () => {
		if (selectedCell) {
			unhighlightCell(paper.findViewByModel(selectedCell));
			if (selectedCell.isLink()) paper.findViewByModel(selectedCell)?.removeTools();
		}
		selectedCell = null;
		callbacks.onClearSelection();
	};
	const addAnchorTools = (link: joint.dia.Link) => {
		const linkView = paper.findViewByModel(link);
		if (!linkView) return;
		linkView.removeTools();
		linkView.addTools(createAnchorToolsView());
	};
	const selectCell = (cell: joint.dia.Cell) => {
		if (selectedCell) {
			unhighlightCell(paper.findViewByModel(selectedCell));
			if (selectedCell.isLink()) paper.findViewByModel(selectedCell)?.removeTools();
		}
		if (cell.isLink()) normalizeConnectionInteractions(graph, cell);
		selectedCell = cell;
		const data = getDiagramData(cell);
		if (data?.kind === "component") callbacks.onSelectElement(data);
		else if (data?.kind === "connection") callbacks.onSelectLink(data);
		highlightCell(paper.findViewByModel(cell));
		if (cell.isLink()) addAnchorTools(cell);
	};

	paper.on("blank:pointerdown", clearSelection);
	paper.on("element:pointerclick", view => selectCell(view.model));
	paper.on("link:pointerclick", view => selectCell(view.model));
	paper.on("element:pointerup", () => callbacks.onNodeMove(getSnapshot()));
	paper.on("link:connect", linkView => {
		linkView.model.prop("source/anchor", DEFAULT_LINK_ANCHOR);
		linkView.model.prop("target/anchor", DEFAULT_LINK_ANCHOR);
		normalizeConnectionInteractions(graph, linkView.model);
		const data = getDiagramData(linkView.model);
		if (data?.kind === "connection") callbacks.onConnect(data.connection);
		selectCell(linkView.model);
		callbacks.onDomainChange();
		notifyDiagramChange();
	});
	paper.on("link:disconnect", linkView => {
		normalizeConnectionInteractions(graph, linkView.model);
		selectCell(linkView.model);
		callbacks.onDomainChange();
		notifyDiagramChange();
	});

	graph.on(
		"add remove change:data change:source change:target change:vertices change:size",
		notifyDiagramChange
	);
	graph.on(
		"change:position change:size change:source change:target change:labels",
		notifyLayoutChange
	);

	const resizeObserver = new ResizeObserver(() => {
		paper.setDimensions(host.clientWidth, host.clientHeight);
	});
	resizeObserver.observe(host);

	const onMouseDown = (event: MouseEvent) => {
		if ((event.target as HTMLElement).closest(".joint-cell")) return;
		if ((event.target as HTMLElement).closest("button")) return;
		panning = true;
		panStartX = event.clientX;
		panStartY = event.clientY;
		const translation = paper.translate();
		translateX = translation.tx;
		translateY = translation.ty;
		host.style.cursor = "grabbing";
		event.preventDefault();
	};
	const onMouseMove = (event: MouseEvent) => {
		if (!panning) return;
		paper.translate(
			translateX + event.clientX - panStartX,
			translateY + event.clientY - panStartY
		);
	};
	const onMouseUp = () => {
		panning = false;
		host.style.cursor = "";
	};
	const onWheel = (event: WheelEvent) => {
		event.preventDefault();
		const nextScale = Math.max(0.2, Math.min(3, scale + (event.deltaY < 0 ? 0.08 : -0.08)));
		const bounds = host.getBoundingClientRect();
		const mouseX = event.clientX - bounds.left;
		const mouseY = event.clientY - bounds.top;
		const translation = paper.translate();
		paper.scale(nextScale);
		paper.translate(
			mouseX - (mouseX - translation.tx) * (nextScale / scale),
			mouseY - (mouseY - translation.ty) * (nextScale / scale)
		);
		scale = nextScale;
		callbacks.onZoomChange(Math.round(nextScale * 100));
	};
	const onKeyDown = (event: KeyboardEvent) => {
		const target = event.target as HTMLElement;
		if (target.matches("input, select, textarea")) return;
		if (event.key === "Escape") clearSelection();
		if ((event.key === "Delete" || event.key === "Backspace") && selectedCell) {
			const environmentRemoved = removeDiagramCell(graph, selectedCell);
			if (environmentRemoved) callbacks.onEnvironmentIncludedChange(false);
			callbacks.onDomainChange();
			clearSelection();
		}
	};

	host.addEventListener("mousedown", onMouseDown);
	host.addEventListener("wheel", onWheel, { passive: false });
	host.addEventListener("keydown", onKeyDown);
	document.addEventListener("mousemove", onMouseMove);
	document.addEventListener("mouseup", onMouseUp);

	return {
		addComponent: (type, environmentIncluded) => {
			const isEnvironment = type === IComponentType.ENVIRONMENT;
			if (
				isEnvironment &&
				(environmentIncluded ||
					graph.getCells().some(cell => {
						const data = getDiagramData(cell);
						return data?.kind === "component" &&
							data.component.type === IComponentType.ENVIRONMENT;
					}))
			) return;

			const code = isEnvironment ? ENVIRONMENT_CODE : getNextDiagramCode(graph, "C");
			const name = isEnvironment
				? ENVIRONMENT_NAME
				: `${componentTypeToSelectOption(type).label} ${code.split(".")[1]}`;
			const size = DEFAULT_COMPONENT_SIZE;
			const translation = paper.translate();
			const centerX = (host.clientWidth / 2 - translation.tx) / scale;
			const centerY = (host.clientHeight / 2 - translation.ty) / scale;
			const componentData: ComponentData = {
				kind: "component",
				component: {
					clientId: createClientId(),
					name,
					code,
					type,
					border: IComponentBorder.SOLID,
					fatherClientId: null,
					isVisible: true,
					width: size.width,
					height: size.height
				}
			};
			const component = createDiagramCell(componentData, {
				...getDefaultComponentPosition(
					graph.getCells().filter(cell => cell.isElement()).length,
					{ x: centerX, y: centerY },
					size
				)
			});
			graph.addCell(component);
			if (isEnvironment) callbacks.onEnvironmentIncludedChange(true);
			callbacks.onDomainChange();
			selectCell(component);
			notifyDiagramChange();
		},
		applySelected: data => {
			if (!selectedCell) return;
			if (
				(data.kind === "component" && selectedCell.isElement()) ||
				(data.kind === "connection" && selectedCell.isLink())
			) {
				updateDiagramCell(selectedCell, data);
				callbacks.onDomainChange();
				selectCell(selectedCell);
				notifyDiagramChange();
			}
		},
		deleteSelected: () => {
			if (!selectedCell) return;
			if (removeDiagramCell(graph, selectedCell)) callbacks.onEnvironmentIncludedChange(false);
			callbacks.onDomainChange();
			clearSelection();
			notifyDiagramChange();
		},
		clear: () => {
			if (graph.getCells().length === 0) return;
			graph.clear();
			callbacks.onEnvironmentIncludedChange(false);
			callbacks.onDomainChange();
			clearSelection();
			notifyDiagramChange();
		},
		loadSnapshot: snapshot => {
			const componentClientIds = new Set(
				snapshot.components.map(({ data }) => data.component.clientId)
			);
			snapshot.connections.forEach(({ sourceClientId, targetClientId }) => {
				if (!componentClientIds.has(sourceClientId) || !componentClientIds.has(targetClientId)) {
					throw new Error("Cannot hydrate a connection with a missing component endpoint.");
				}
			});

			suppressLayoutTracking = true;
			try {
				graph.clear();
				clearSelection();
				const translation = paper.translate();
				const center = {
					x: (host.clientWidth / 2 - translation.tx) / scale,
					y: (host.clientHeight / 2 - translation.ty) / scale
				};
				const cellsByClientId = new Map<string, joint.dia.Element>();
				snapshot.components.forEach(({ data, position }, index) => {
					const component = createDiagramCell(
						data,
						position ?? getDefaultComponentPosition(index, center, {
							width: data.component.width,
							height: data.component.height
						})
					);
					if (!component.isElement()) {
						throw new Error("Expected a component element while hydrating the control structure.");
					}
					graph.addCell(component);
					cellsByClientId.set(data.component.clientId, component);
				});

				snapshot.connections.forEach(({
					data,
					sourceClientId,
					targetClientId,
					sourceAnchor,
					targetAnchor
				}) => {
					const source = cellsByClientId.get(sourceClientId);
					const target = cellsByClientId.get(targetClientId);
					if (!source || !target) {
						throw new Error("Cannot hydrate a connection with a missing component endpoint.");
					}

					const link = createConnectionCell(data.connection);
					link.source({
						id: String(source.id),
						anchor: sourceAnchor
							? { name: "sideRatio", args: sourceAnchor }
							: DEFAULT_LINK_ANCHOR
					});
					link.target({
						id: String(target.id),
						anchor: targetAnchor
							? { name: "sideRatio", args: targetAnchor }
							: DEFAULT_LINK_ANCHOR
					});
					graph.addCell(link);
				});

				callbacks.onEnvironmentIncludedChange(
					snapshot.components.some(
						({ data }) => data.component.type === IComponentType.ENVIRONMENT
					)
				);
			} finally {
				lastLayoutKey = getLayoutKey();
				suppressLayoutTracking = false;
			}
			notifyDiagramChange();
		},
		setZoom: nextScale => {
			scale = Math.max(0.2, Math.min(3, nextScale));
			paper.scale(scale);
			callbacks.onZoomChange(Math.round(scale * 100));
		},
		zoomBy: delta => {
			scale = Math.max(0.2, Math.min(3, scale + delta));
			paper.scale(scale);
			callbacks.onZoomChange(Math.round(scale * 100));
		},
		resetView: () => {
			scale = 1;
			paper.scale(scale);
			paper.translate(0, 0);
			callbacks.onZoomChange(100);
		},
		getSnapshot,
		exportSvg: () => {
			if (graph.getCells().length === 0) return null;

			const contentBounds = ["cells", "labels"]
				.map(layer => paper.getLayerNode(layer).getBBox())
				.filter(bounds => bounds.width > 0 && bounds.height > 0);
			if (contentBounds.length === 0) return null;

			const left = Math.min(...contentBounds.map(bounds => bounds.x));
			const top = Math.min(...contentBounds.map(bounds => bounds.y));
			const right = Math.max(
				...contentBounds.map(bounds => bounds.x + bounds.width)
			);
			const bottom = Math.max(
				...contentBounds.map(bounds => bounds.y + bounds.height)
			);

			const padding = 24;
			const width = Math.ceil(right - left + padding * 2);
			const height = Math.ceil(bottom - top + padding * 2);
			const svg = cloneSvgWithComputedStyles(paper.svg);
			svg.setAttribute("xmlns", "http://www.w3.org/2000/svg");
			svg.setAttribute("width", String(width));
			svg.setAttribute("height", String(height));
			svg.setAttribute(
				"viewBox",
				`${left - padding} ${top - padding} ${width} ${height}`
			);
			svg.querySelectorAll(".joint-viewport").forEach(viewport => {
				viewport.removeAttribute("transform");
			});
			svg.querySelector(".joint-tools")?.remove();
			svg.querySelector(".joint-background")?.remove();
			svg.querySelectorAll(".highlight-stroke").forEach(highlight => {
				highlight.remove();
			});

			return { svg: new XMLSerializer().serializeToString(svg), width, height };
		},
		dispose: () => {
			resizeObserver.disconnect();
			host.removeEventListener("mousedown", onMouseDown);
			host.removeEventListener("wheel", onWheel);
			host.removeEventListener("keydown", onKeyDown);
			document.removeEventListener("mousemove", onMouseMove);
			document.removeEventListener("mouseup", onMouseUp);
			paper.remove();
			graph.off();
			graph.clear();
		}
	};
}
