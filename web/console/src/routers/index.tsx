/*
 * Copyright 2022 Nightingale Team
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */
import React, { useEffect, useContext } from 'react';
import { Switch, Route, useLocation, Redirect, useHistory } from 'react-router-dom';
import querystring from 'query-string';
import _ from 'lodash';
import { getMenuPerm } from '@/services/common';
import { CommonStateContext } from '@/App';
import Page403 from '@/pages/notFound/Page403';
import NotFound from '@/pages/notFound';
import Login from '@/pages/login';
import Overview from '@/pages/login/overview';
import LoginCallback from '@/pages/loginCallback';
import LoginCallbackCAS from '@/pages/loginCallback/cas';
import LoginCallbackOAuth from '@/pages/loginCallback/oauth';
import AlertRules, { Add as AlertRuleAdd, Edit as AlertRuleEdit } from '@/pages/alertRules';
import AlertRulesBuiltin, { Detail as AlertRulesBuiltinDetail } from '@/pages/alertRulesBuiltin';
import Profile from '@/pages/account/profile';
import { List as Dashboard, Detail as DashboardDetail, Share as DashboardShare } from '@/pages/dashboard';
import Chart from '@/pages/chart';
import Groups from '@/pages/user/groups';
import Users from '@/pages/user/users';
import Business from '@/pages/user/business';
import DutyList from '@/pages/user/duty';
import DutyDetail from '@/pages/user/duty/detail';
import { Metric as MetricExplore, Log as LogExplore } from '@/pages/explorer';
import IndexPatterns, { Fields as IndexPatternFields } from '@/pages/log/IndexPatterns';
import ObjectExplore from '@/pages/monitor/object';
import Shield, { Add as AddShield, Edit as ShieldEdit } from '@/pages/warning/shield';
import Subscribe, { Add as SubscribeAdd, Edit as SubscribeEdit } from '@/pages/warning/subscribe';
import Event from '@/pages/event';
import EventDetail from '@/pages/event/detail';
import AlertStrategy from '@/pages/alertStrategy';
import AssignmentRules from '@/pages/assignmentRules';
import IncidentList from '@/pages/incident/list';
import IncidentDetail from '@/pages/incident/detail';
import AlertList from '@/pages/alertList';
import historyEvents from '@/pages/historyEvents';
import Targets from '@/pages/targets';
import Demo from '@/pages/demo';
import TaskTpl from '@/pages/taskTpl';
import TaskTplAdd from '@/pages/taskTpl/add';
import TaskTplDetail from '@/pages/taskTpl/detail';
import TaskTplModify from '@/pages/taskTpl/modify';
import TaskTplClone from '@/pages/taskTpl/clone';
import Task from '@/pages/task';
import TaskAdd from '@/pages/task/add';
import TaskResult from '@/pages/task/result';
import TaskDetail from '@/pages/task/detail';
import Version from '@/pages/help/version';
import Servers from '@/pages/help/servers';
import Datasource, { Form as DatasourceAdd } from '@/pages/datasource';
import RecordingRule, { Add as RecordingRuleAdd, Edit as RecordingRuleEdit } from '@/pages/recordingRules';
import { Dependencies as TraceDependencies } from '@/pages/tracePage/Explorer';
import TraceList from '@/pages/tracePage/Manage';
import LlmManage from '@/pages/llm';
import TraceView from '@/pages/tracePage/TraceView';
import DashboardBuiltin, { Detail as DashboardBuiltinDetail } from '@/pages/dashboardBuiltin';
import Permissions from '@/pages/permissions';
import SSOConfigs from '@/pages/help/SSOConfigs';
import NotificationTpls from '@/pages/help/NotificationTpls';
import NotificationSettings from '@/pages/help/NotificationSettings';
import MigrateDashboards from '@/pages/help/migrate';
import IBEX from '@/pages/help/NotificationSettings/IBEX';
import VariableConfigs from '@/pages/variableConfigs';
import SiteSettings from '@/pages/siteSettings';
import ImplodedCenter from '@/pages/implodedCenter';
import ImplodedDetail from '@/pages/implodedCenter/detail';
import AlertTemplate from '@/pages/alertTemplate';
import AlertTemplateDetail from '@/pages/alertTemplate/detail';
import DataAnalysis from '@/pages/dataAnalysis';
import ResourceSubscription from '@/pages/resourceSubscription';
import Iframe from '@/components/pageLayout/Iframe';
import AppList from '@/pages/appList';
import Grafana from '@/pages/grafana';
import FrontendApm from '@/pages/frontend/apm';
import FrontendApp from '@/pages/frontend/appList';
import ApmOnboarding from '@/pages/apmOnboarding';
import { dynamicPackages, Entry } from '@/utils';
// @ts-ignore
import { Jobs as StrategyBrain } from 'plus:/datasource/anomaly';
// @ts-ignore
import plusLoader from 'plus:/utils/loader';
// @ts-ignore
import useIsPlus from 'plus:/components/useIsPlus';
import PaasInstance from '@/pages/paasMonitor/instance';
import PaasChart from '@/pages/paasMonitor/chart';

import IndicatorCustomList from '@/pages/indicator/custom/list';
import CreateIndicator from '@/pages/indicator/custom/create';
import IndicatorDetail from '@/pages/indicator/custom/detail';

import IndicatorSystemList from '@/pages/indicator/system/list';
import CreateSystemIndicator from '@/pages/indicator/system/create';
import IndicatorSystemDetail from '@/pages/indicator/system/detail';



const Packages = dynamicPackages();
let lazyRoutes = Packages.reduce((result: any, module: Entry) => {
  return (result = result.concat(module.routes));
}, []);

function RouteWithSubRoutes(route) {
  return <Route path={route.path} render={(props) => <route.component {...props} routes={route.routes} />} />;
}

export default function Content() {
  const location = useLocation();
  const history = useHistory();
  const isPlus = useIsPlus();
  const { profile, siteInfo } = useContext(CommonStateContext);
  // 仪表盘在全屏和暗黑主题下需要定义个 dark 样式名
  let themeClassName = '';
  if (location.pathname.indexOf('/dashboard') === 0) {
    const query = querystring.parse(location.search);
    if (query?.themeMode === 'dark') {
      themeClassName = 'theme-dark';
    }
  }

  useEffect(() => {
    if (profile?.roles?.length > 0 && location.pathname !== '/') {
      if (profile?.roles.indexOf('Admin') === -1) {
        getMenuPerm().then((res) => {
          const { dat } = res;
          // 如果没有权限则重定向到 403 页面
          if (
            _.every(dat, (item) => {
              return location.pathname.indexOf(item) === -1;
            })
          ) {
            history.push('/403');
          }
        });
      }
    }
  }, []);

  return (
    <div className={`content ${themeClassName}`}>
      <Switch>
        <Route path='/demo' component={Demo} />
        <Route path='/overview' component={Overview} />
        <Route path='/login' component={Login} exact />
        <Route path='/callback' component={LoginCallback} exact />
        <Route path='/callback/cas' component={LoginCallbackCAS} exact />
        <Route path='/callback/oauth' component={LoginCallbackOAuth} exact />
        <Route path='/metric/explorer' component={MetricExplore} exact />
        <Route path='/log/explorer' component={LogExplore} exact />
        <Route path='/log/index-patterns' component={IndexPatterns} exact />
        <Route path='/log/index-patterns/:id' component={IndexPatternFields} exact />
        <Route path='/object/explorer' component={ObjectExplore} exact />
        <Route path='/busi-groups' component={Business} />
        <Route path='/users' component={Users} />
        <Route path='/user-groups' component={Groups} />
        <Route path='/duty-manage' component={DutyList} exact />
        <Route path='/duty-manage/detail/:id' component={DutyDetail} exact />
        <Route path='/account/profile/:tab' component={Profile} />

        <Route path='/dashboard/:id' exact component={DashboardDetail} />
        <Route path='/dashboards/:id' exact component={DashboardDetail} />
        <Route path='/dashboards/share/:id' component={DashboardShare} />
        <Route path='/dashboards' component={Dashboard} />
        <Route path='/dashboards-built-in' exact component={DashboardBuiltin} />
        <Route path='/dashboards-built-in/detail' exact component={DashboardBuiltinDetail} />
        <Route path='/chart/:ids' component={Chart} />

        <Route exact path='/alert-rules/add/:bgid' component={AlertRuleAdd} />
        <Route exact path='/alert-rules/edit/:id' component={AlertRuleEdit} />
        <Route exact path='/alert-rules' component={AlertRules} />
        <Route exact path='/alert-rules-built-in' component={AlertRulesBuiltin} />
        <Route exact path='/alert-rules-built-in/detail' component={AlertRulesBuiltinDetail} />
        <Route exact path='/alert-rules/brain/:id' component={StrategyBrain} />
        <Route exact path='/alert-mutes' component={Shield} />
        <Route exact path='/alert-mutes/add/:from?' component={AddShield} />
        <Route exact path='/alert-mutes/edit/:id' component={ShieldEdit} />
        <Route exact path='/alert-subscribes' component={Subscribe} />
        <Route exact path='/alert-subscribes/add' component={SubscribeAdd} />
        <Route exact path='/alert-subscribes/edit/:id' component={SubscribeEdit} />

        <Route exact path='/assignment-rules' component={AssignmentRules} />

        {!isPlus && [
          <Route key='recording-rules' exact path='/recording-rules/:id?' component={RecordingRule} />,
          <Route key='recording-rules-add' exact path='/recording-rules/add/:group_id' component={RecordingRuleAdd} />,
          <Route key='recording-rules-edit' exact path='/recording-rules/edit/:id' component={RecordingRuleEdit} />,
        ]}

        <Route exact path='/apm' component={Grafana} />
        <Route exact path='/access' component={ApmOnboarding} />
        <Route exact path='/appList' component={AppList} />
        <Route exact path='/frontend-monitor/appList' component={FrontendApp} />
        <Route exact path='/frontend-monitor/apm' component={FrontendApm} />
        <Route exact path='/dataAnalysis' component={DataAnalysis} />
        <Route exact path='/alert-cur-events' component={Event} />
        <Route exact path='/alert-rules/alert-his-events' component={historyEvents} />
        <Route exact path='/alert-cur-events/:eventId' component={EventDetail} />
        <Route exact path='/alert-his-events/:eventId' component={EventDetail} />
        <Route exact path='/alert-strategy' component={AlertStrategy} />
        <Route exact path='/incident' component={IncidentList} />
        <Route exact path='/incident/detail' component={IncidentDetail} />
        <Route exact path='/alert' component={AlertList} />
        <Route exact path='/targets' component={Targets} />

        <Route exact path='/implodedCenter' component={ImplodedCenter} />
        <Route exact path='/implodedCenter/:type' component={ImplodedDetail} />

        <Route exact path='/alert-template' component={AlertTemplate} />
        <Route exact path='/alert-template/add' component={AlertTemplateDetail} />

        <Route exact path='/resource/subscription' component={ResourceSubscription} />

        <Route exact path='/paas/instance-config' component={PaasInstance} />
        <Route exact path='/paas/chart' component={PaasChart} />

        <Route exact path='/job-tpls' component={TaskTpl} />
        <Route exact path='/job-tpls/add' component={TaskTplAdd} />
        <Route exact path='/job-tpls/add/task' component={TaskAdd} />
        <Route exact path='/job-tpls/:id/detail' component={TaskTplDetail} />
        <Route exact path='/job-tpls/:id/modify' component={TaskTplModify} />
        <Route exact path='/job-tpls/:id/clone' component={TaskTplClone} />
        <Route exact path='/job-tasks' component={Task} />
        <Route exact path='/job-tasks/add' component={TaskAdd} />
        <Route exact path='/job-tasks/:id/result' component={TaskResult} />
        <Route exact path='/job-tasks/:id/detail' component={TaskDetail} />
        <Route exact path='/ibex-settings' component={IBEX} />

        <Route exact path='/help/version' component={Version} />
        <Route exact path='/help/servers' component={Servers} />
        <Route exact path='/help/source' component={Datasource} />
        <Route exact path='/help/source/:action/:type' component={DatasourceAdd} />
        <Route exact path='/help/source/:action/:type/:id' component={DatasourceAdd} />
        <Route exact path='/help/sso' component={SSOConfigs} />
        <Route exact path='/help/notification-tpls' component={NotificationTpls} />
        <Route exact path='/help/notification-settings' component={NotificationSettings} />
        <Route exact path='/help/migrate' component={MigrateDashboards} />
        <Route exact path='/help/variable-configs' component={VariableConfigs} />

        <Route exact path='/indicator/custom' component={IndicatorCustomList} />
        <Route exact path='/indicator/custom/create' component={CreateIndicator} />
        <Route exact path='/indicator/custom/detail/:id' component={IndicatorDetail} />
        <Route exact path='/indicator/system' component={IndicatorSystemList} />
        <Route exact path='/indicator/system/create' component={CreateSystemIndicator} />
        <Route exact path='/indicator/system/detail/:id' component={IndicatorSystemDetail} />



        <Route exact path='/trace/detail' component={TraceView} />
        <Route exact path='/trace/dependencies' component={TraceDependencies} />
        <Route exact path='/trace' component={TraceList} />
        <Route exact path='/llm/trace' component={LlmManage} />

        <Route exact path='/permissions' component={Permissions} />

        <Route exact path='/site-settings' component={SiteSettings} />

        <Route exact path='/iframe' component={Iframe} />

        {lazyRoutes.map((route, i) => (
          <RouteWithSubRoutes key={i} {...route} />
        ))}
        {_.map(plusLoader.routes, (route, i) => (
          <RouteWithSubRoutes key={i} {...route} />
        ))}
        <Route path='/' exact>
          <Redirect to={siteInfo?.home_page_url || '/apm'} />
        </Route>
        <Route path='/403' component={Page403} />
        <Route path='/404' component={NotFound} />
        <Route path='*' component={NotFound} />
      </Switch>
    </div>
  );
}
