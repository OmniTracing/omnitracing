package nebula

// 边模型
type EdgeModel struct {
	Source string `json:"source"`
	Target string `json:"target"`
	Ext    string `json:"ext"`
}

func NewEdgeModel(source string, target string, requestInfo string) *EdgeModel {
	return &EdgeModel{source, target, requestInfo}
}
